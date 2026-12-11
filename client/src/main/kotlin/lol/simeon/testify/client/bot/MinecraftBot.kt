package lol.simeon.testify.client.bot

import java.net.InetSocketAddress
import java.net.Socket
import java.time.Duration
import java.time.Instant
import java.util.Collections
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import lol.simeon.testify.core.annotation.TestifyPreview
import lol.simeon.testify.core.bot.BotController
import lol.simeon.testify.core.bot.BotEventType
import lol.simeon.testify.core.bot.BotTranscript
import lol.simeon.testify.core.model.BlockFace
import lol.simeon.testify.core.model.BlockPosition
import lol.simeon.testify.core.model.BotLocation
import lol.simeon.testify.core.model.BotProfile
import lol.simeon.testify.core.model.DisconnectReason
import lol.simeon.testify.core.model.Hand
import lol.simeon.testify.core.model.MinecraftVersion
import lol.simeon.testify.core.model.PlayerInfo
import lol.simeon.testify.core.model.ServerAddress
import lol.simeon.testify.core.model.StatusResponse
import lol.simeon.testify.protocol.codec.PacketWriter
import lol.simeon.testify.protocol.exception.ServerDisconnectException
import lol.simeon.testify.protocol.registry.PlayPackets
import lol.simeon.testify.protocol.registry.ProtocolRegistry
import lol.simeon.testify.protocol.status.StatusClient
import lol.simeon.testify.protocol.text.DisconnectParser
import lol.simeon.testify.protocol.text.TextComponentDecoder
import lol.simeon.testify.protocol.transport.PacketFrame
import lol.simeon.testify.protocol.transport.PacketTransport

@OptIn(TestifyPreview::class)
@Suppress("TooManyFunctions", "LargeClass")
public class MinecraftBot(
    override val address: ServerAddress,
    override val version: MinecraftVersion,
    override val profile: BotProfile,
    private val statusClient: StatusClient = StatusClient(),
    /** Client locale sent in client information, as `Player.locale()` reports it, e.g. `de_de`. */
    public val locale: String = DEFAULT_LOCALE,
) : BotController {
    init {
        require(locale.length in 1..MAX_LOCALE_LENGTH) {
            "Client locale must be 1 to $MAX_LOCALE_LENGTH characters long."
        }
    }

    private val registry = ProtocolRegistry.forVersion(version)
    private val scoreboard = ScoreboardTracker(version, registry.play, profile.name)
    @Volatile
    private var connectedLatch = CountDownLatch(1)

    @Volatile
    private var disconnectLatch = CountDownLatch(1)

    @Volatile
    private var containerOpenLatch = CountDownLatch(1)

    @Volatile
    private var activeContainerId: Int? = null

    @Volatile
    private var activeContainerStateId: Int = 0

    private val players = Collections.synchronizedList(mutableListOf<PlayerInfo>())
    private val pendingSuggestions = ConcurrentHashMap<Int, CompletableFuture<List<String>>>()
    private val nextSuggestionId = AtomicInteger()
    private val movementLock = Any()

    /** Input flags the bot keeps pressed (sneak) and ORs into every player-input packet; guarded by [movementLock]. */
    private var heldInputFlags = INPUT_NONE

    @Volatile
    private var socket: Socket? = null

    @Volatile
    private var transport: PacketTransport? = null

    @Volatile
    private var state: BotState = BotState.DISCONNECTED

    @Volatile
    private var latestStatus: StatusResponse? = null

    @Volatile
    private var currentLocation: BotLocation = BotLocation()


    @Volatile
    private var currentHotbarSlot: Int = 0

    @Volatile
    private var playerEntityId: Int? = null

    /** Set by a respawn (death or world change) until the position sync that follows it is acknowledged. */
    @Volatile
    private var awaitingRespawnPosition: Boolean = false

    /** Set from that position sync until the chunk at the bot's position has arrived. */
    @Volatile
    private var awaitingRespawnChunk: Boolean = false

    /** Chunks (x to z) received since the last respawn; only touched by the reader thread after [connect]. */
    private val respawnChunks = mutableSetOf<Pair<Int, Int>>()

    private val activeTransport: PacketTransport
        get() = checkNotNull(transport) { "Bot transport is not initialized." }

    override val transcript: BotTranscript = BotTranscript()

    @Volatile
    override var lastDisconnectReason: DisconnectReason? = null
        private set

    override val connectedPlayers: List<PlayerInfo>
        get() = players.toList()

    override val location: BotLocation
        get() = currentLocation

    override val selectedHotbarSlot: Int
        get() = currentHotbarSlot

    override val entityId: Int
        get() = checkNotNull(playerEntityId) { "Bot ${profile.name} has not received its play login packet yet." }

    override val isConnected: Boolean
        get() = state == BotState.PLAY && connectedLatch.count == 0L

    /** Latest status response sampled before login, when available. */
    public val observedStatus: StatusResponse?
        get() = latestStatus

    override fun connect() {
        check(state == BotState.DISCONNECTED) { "Bot is already connected or connecting." }
        connectedLatch = CountDownLatch(1)
        disconnectLatch = CountDownLatch(1)
        containerOpenLatch = CountDownLatch(1)
        activeContainerId = null
        activeContainerStateId = 0
        awaitingRespawnPosition = false
        awaitingRespawnChunk = false
        respawnChunks.clear()
        scoreboard.clear()
        lastDisconnectReason = null
        playerEntityId = null
        synchronized(movementLock) { heldInputFlags = INPUT_NONE }
        latestStatus = runCatching { statusClient.ping(address, version) }.getOrNull()
        refreshPlayersFromStatus()
        state = BotState.CONNECTING
        val newSocket = Socket()
        newSocket.soTimeout = READ_TIMEOUT_MILLIS
        newSocket.connect(InetSocketAddress(address.host, address.port), CONNECT_TIMEOUT_MILLIS)
        socket = newSocket
        transport = PacketTransport(newSocket.getInputStream(), newSocket.getOutputStream())
        try {
            performOfflineLogin()
            state = BotState.PLAY
            startReaderThread()
            requirePlayLogin()
            announcePlayerLoaded()
        } catch (failure: Throwable) {
            state = BotState.DISCONNECTED
            closeSocket()
            throw failure
        }
    }

    /**
     * What this player's sidebar shows now, or null when no objective is in the sidebar slot.
     *
     * Scoreboard packets arrive asynchronously after joins and ticks; use [awaitSidebar] to wait for them.
     */
    public fun sidebar(): Sidebar? = scoreboard.sidebar()

    /** The scoreboard team called [name] as this client knows it, or null when there is none. */
    public fun team(name: String): TeamInfo? = scoreboard.team(name)

    /** The team that [entry], a player name or other score holder, belongs to, or null when it is in none. */
    public fun teamOf(entry: String): TeamInfo? = scoreboard.teamOf(entry)

    /** Tab-list header, footer and the text shown for each listed player. */
    public fun tabList(): TabList = scoreboard.tabList()

    /**
     * Waits until the sidebar shows something [predicate] accepts and returns it.
     *
     * @throws IllegalStateException when no such sidebar appears within [timeout].
     */
    public fun awaitSidebar(
        timeout: Duration = Duration.ofSeconds(10),
        predicate: (Sidebar) -> Boolean = { true },
    ): Sidebar =
        checkNotNull(scoreboard.await("sidebar", timeout, ::sidebar) { it != null && predicate(it) })

    /**
     * Waits until the team of [entry] satisfies [predicate] and returns it; the team is null while [entry] is in
     * none, so `awaitTeamOf("Alice") { it == null }` waits for Alice to leave her team.
     *
     * @throws IllegalStateException when that does not happen within [timeout].
     */
    public fun awaitTeamOf(
        entry: String,
        timeout: Duration = Duration.ofSeconds(10),
        predicate: (TeamInfo?) -> Boolean = { it != null },
    ): TeamInfo? = scoreboard.await("team of $entry", timeout, { teamOf(entry) }, predicate)

    /**
     * Waits until the tab list satisfies [predicate] and returns it.
     *
     * @throws IllegalStateException when that does not happen within [timeout].
     */
    public fun awaitTabList(timeout: Duration = Duration.ofSeconds(10), predicate: (TabList) -> Boolean): TabList =
        scoreboard.await("tab list", timeout, ::tabList, predicate)

    override fun disconnect(reason: String) {
        lastDisconnectReason = DisconnectReason(reason)
        transcript.record(BotEventType.DISCONNECTED, reason)
        state = BotState.DISCONNECTED
        closeSocket()
        disconnectLatch.countDown()
    }

    override fun awaitDisconnect(timeout: Duration): DisconnectReason? {
        disconnectLatch.await(timeout.toMillis(), TimeUnit.MILLISECONDS)
        return lastDisconnectReason
    }

    override fun awaitConnected(timeout: Duration): Boolean {
        if (!isConnected) {
            connectedLatch.await(timeout.toMillis(), TimeUnit.MILLISECONDS)
        }
        return isConnected
    }

    override fun chat(message: String) {
        require(message.length <= MAX_CHAT_LENGTH) { "Chat messages cannot exceed $MAX_CHAT_LENGTH characters." }
        transcript.record(BotEventType.CHAT_SENT, message)
        sendPlayPacket(registry.play.chatMessageServerbound) {
            writeString(message)
            writeLong(Instant.now().toEpochMilli())
            writeLong(0L)
            writeBoolean(false)
            writeEmptyLastSeenUpdate()
        }
    }

    override fun command(command: String) {
        val normalized = command.removePrefix("/")
        require(normalized.isNotBlank()) { "Command cannot be blank." }
        transcript.record(BotEventType.COMMAND_SENT, normalized)
        sendPlayPacket(registry.play.chatCommandServerbound) {
            writeString(normalized)
        }
    }

    override fun tabComplete(text: String, timeout: Duration): List<String> {
        val transactionId = nextSuggestionId.incrementAndGet()
        val response = CompletableFuture<List<String>>()
        pendingSuggestions[transactionId] = response
        try {
            transcript.record(BotEventType.ACTION_SENT, "tab_complete id=$transactionId text=$text")
            sendPlayPacket(registry.play.commandSuggestionServerbound) {
                writeVarInt(transactionId)
                writeString(text)
            }
            return response.get(timeout.toMillis(), TimeUnit.MILLISECONDS)
        } catch (timedOut: TimeoutException) {
            throw IllegalStateException("No command suggestions for \"$text\" arrived within $timeout.", timedOut)
        } finally {
            pendingSuggestions.remove(transactionId)
        }
    }

    override fun walkForward(ticks: Int) {
        requirePositiveTicks(ticks)
        moveFacing(forwardTicks = ticks)
    }

    override fun walkBackward(ticks: Int) {
        requirePositiveTicks(ticks)
        moveFacing(forwardTicks = -ticks)
    }

    override fun strafeLeft(ticks: Int) {
        requirePositiveTicks(ticks)
        moveFacing(strafeTicks = -ticks)
    }

    override fun strafeRight(ticks: Int) {
        requirePositiveTicks(ticks)
        moveFacing(strafeTicks = ticks)
    }

    override fun jump() {
        val startY = currentLocation.y
        move(yDelta = JUMP_DELTA, onGround = false, inputFlags = INPUT_JUMP)
        moveTo(currentLocation.copy(y = startY, onGround = true))
    }

    override fun setSneaking(enabled: Boolean) {
        transcript.record(BotEventType.ACTION_SENT, if (enabled) "start_sneaking" else "stop_sneaking")
        synchronized(movementLock) {
            heldInputFlags = if (enabled) heldInputFlags or INPUT_SHIFT else heldInputFlags and INPUT_SHIFT.inv()
        }
        sendPlayerInput(INPUT_NONE)
        sendClientTickEnd()
    }

    override fun look(yaw: Float, pitch: Float) {
        val next = synchronized(movementLock) {
            currentLocation.copy(yaw = yaw, pitch = pitch).also { currentLocation = it }
        }
        transcript.record(BotEventType.MOVEMENT_SENT, "look yaw=$yaw pitch=$pitch location=$next")
        sendPlayPacket(registry.play.playerRotationServerbound) {
            writeFloat(yaw)
            writeFloat(pitch)
            writeMovementFlags(next.onGround)
        }
        sendClientTickEnd()
    }

    override fun selectHotbarSlot(slot: Int) {
        require(slot in HOTBAR_RANGE) { "Hotbar slot must be between 0 and 8." }
        currentHotbarSlot = slot
        transcript.record(BotEventType.ACTION_SENT, "select_hotbar_slot $slot")
        sendPlayPacket(registry.play.setHeldItemServerbound) {
            writeShort(slot)
        }
    }

    override fun useHeldItem(hand: Hand) {
        transcript.record(BotEventType.ACTION_SENT, "use_item ${hand.name.lowercase()}")
        val rotation = synchronized(movementLock) { currentLocation }
        // The server snaps the player to this rotation before ray-tracing, so it must be the bot's own.
        sendPlayPacket(registry.play.useItemServerbound) {
            writeVarInt(hand.protocolId)
            writeVarInt(nextSequence())
            writeFloat(rotation.yaw)
            writeFloat(rotation.pitch)
        }
    }

    override fun swing(hand: Hand) {
        // 26.3 replaced `swing` with the payload-less `punch`, which the server always applies to the main hand.
        val punch = version >= MinecraftVersion.V26_3
        require(!punch || hand == Hand.MAIN) { "Minecraft ${version.id} has no off-hand swing packet." }
        transcript.record(BotEventType.ACTION_SENT, "swing ${hand.name.lowercase()}")
        sendPlayPacket(registry.play.swingServerbound) {
            if (!punch) writeVarInt(hand.protocolId)
        }
        sendClientTickEnd()
    }

    override fun interactBlock(position: BlockPosition, face: BlockFace, hand: Hand) {
        transcript.record(BotEventType.ACTION_SENT, "interact_block $position $face ${hand.name.lowercase()}")
        sendUseItemOn(position, face, hand)
    }

    override fun openChest(position: BlockPosition, face: BlockFace, hand: Hand) {
        transcript.record(BotEventType.ACTION_SENT, "open_chest $position $face ${hand.name.lowercase()}")
        activeContainerId = null
        activeContainerStateId = 0
        containerOpenLatch = CountDownLatch(1)
        sendUseItemOn(position, face, hand)
    }

    override fun placeItemInChest(chestSlot: Int, playerInventorySlot: Int) {
        requireContainerSlot(chestSlot, "Chest slot")
        requireContainerSlot(playerInventorySlot, "Player inventory slot")
        transcript.record(
            BotEventType.ACTION_SENT,
            "place_item_in_chest chestSlot=$chestSlot playerInventorySlot=$playerInventorySlot",
        )
        sendContainerLeftClick(playerInventorySlot)
        sendContainerLeftClick(chestSlot)
    }

    override fun takeItemFromChest(chestSlot: Int, playerInventorySlot: Int) {
        requireContainerSlot(chestSlot, "Chest slot")
        requireContainerSlot(playerInventorySlot, "Player inventory slot")
        transcript.record(
            BotEventType.ACTION_SENT,
            "take_item_from_chest chestSlot=$chestSlot playerInventorySlot=$playerInventorySlot",
        )
        sendContainerLeftClick(chestSlot)
        sendContainerLeftClick(playerInventorySlot)
    }

    override fun placeBlock(position: BlockPosition, face: BlockFace, hand: Hand) {
        transcript.record(BotEventType.ACTION_SENT, "place_block $position $face ${hand.name.lowercase()}")
        sendUseItemOn(position, face, hand)
    }

    override fun breakBlock(position: BlockPosition, face: BlockFace) {
        transcript.record(BotEventType.ACTION_SENT, "break_block $position $face")
        sendPlayerAction(START_DESTROY_BLOCK, position, face)
        sendPlayerAction(STOP_DESTROY_BLOCK, position, face)
    }

    private fun sendUseItemOn(position: BlockPosition, face: BlockFace, hand: Hand) {
        sendPlayPacket(registry.play.useItemOnServerbound) {
            writeVarInt(hand.protocolId)
            writePosition(position)
            writeVarInt(face.ordinal)
            writeFloat(0.5f)
            writeFloat(0.5f)
            writeFloat(0.5f)
            writeBoolean(false)
            writeBoolean(false)
            writeVarInt(nextSequence())
        }
    }

    private fun sendPlayerAction(action: Int, position: BlockPosition, face: BlockFace) {
        sendPlayPacket(registry.play.playerActionServerbound) {
            writeVarInt(action)
            writePosition(position)
            writeByte(face.ordinal)
            writeVarInt(nextSequence())
        }
    }

    private fun sendContainerLeftClick(slot: Int) {
        val containerId = awaitActiveContainer()
        sendPlayPacket(registry.play.containerClickServerbound) {
            writeVarInt(containerId)
            writeVarInt(activeContainerStateId)
            writeShort(slot)
            writeByte(LEFT_MOUSE_BUTTON)
            writeVarInt(CONTAINER_CLICK_PICKUP)
            writeVarInt(0)
            writeEmptyHashedStack()
        }
    }

    private fun awaitActiveContainer(): Int {
        val ready = containerOpenLatch.await(CONTAINER_OPEN_TIMEOUT_MILLIS, TimeUnit.MILLISECONDS)
        check(ready || containerOpenLatch.count == 0L) { "Bot does not have a ready chest/container menu." }
        return checkNotNull(activeContainerId) { "Bot does not have an open chest/container menu." }
    }

    override fun interactEntity(entityId: Int, hand: Hand, sneaking: Boolean) {
        val event = "interact_entity $entityId ${hand.name.lowercase()} sneaking=$sneaking"
        transcript.record(BotEventType.ACTION_SENT, event)
        sendPlayPacket(registry.play.interactServerbound) {
            writeVarInt(entityId)
            if (version >= MinecraftVersion.V26_1_1) {
                writeVarInt(hand.protocolId)
                writeByte(ZERO_LP_VEC3)
            } else {
                writeVarInt(INTERACT_TYPE_INTERACT)
                writeVarInt(hand.protocolId)
            }
            writeBoolean(sneaking)
        }
    }

    override fun attack(entityId: Int) {
        transcript.record(BotEventType.ACTION_SENT, "attack $entityId")
        val attackPacket = registry.play.attackServerbound
        if (attackPacket != null) {
            sendPlayPacket(attackPacket) { writeVarInt(entityId) }
        } else {
            val sneaking = synchronized(movementLock) { heldInputFlags and INPUT_SHIFT != 0 }
            sendPlayPacket(registry.play.interactServerbound) {
                writeVarInt(entityId)
                writeVarInt(INTERACT_TYPE_ATTACK)
                writeBoolean(sneaking)
            }
        }
        swing(Hand.MAIN)
    }

    override fun close() {
        disconnect("Closed")
    }

    private fun performOfflineLogin() {
        try {
            OfflineLoginFlow(address, version, profile, locale).enterPlay(activeTransport)
        } catch (disconnect: ServerDisconnectException) {
            lastDisconnectReason = disconnect.reason
            throw disconnect
        }
    }

    private fun startReaderThread() {
        thread(
            start = true,
            isDaemon = true,
            name = "testify-${profile.name}-reader",
        ) {
            while (state == BotState.PLAY) {
                runCatching { activeTransport.readFrame() }
                    .onSuccess(::handlePlayFrame)
                    .onFailure {
                        if (state == BotState.PLAY) {
                            lastDisconnectReason = DisconnectReason(it.message ?: "Connection closed")
                            state = BotState.DISCONNECTED
                            disconnectLatch.countDown()
                        }
                        return@thread
                    }
            }
        }
    }

    // One branch per handled packet; splitting the dispatch would only hide it.
    @Suppress("CyclomaticComplexMethod")
    private fun handlePlayFrame(frame: PacketFrame) {
        when {
            frame.id == registry.play.keepAliveClientbound -> handlePlayKeepAlive(frame)
            frame.id == registry.play.loginClientbound -> handlePlayLogin(frame)
            frame.id == registry.play.pingClientbound -> handlePlayPing(frame)
            frame.id == registry.play.disconnectClientbound -> handlePlayDisconnect(frame)
            frame.id == registry.play.playerPositionClientbound -> handlePlayerPosition(frame)
            frame.id == registry.play.respawnClientbound -> handleRespawn(frame)
            frame.id == registry.play.levelChunkClientbound -> handleLevelChunk(frame)
            frame.id == registry.play.openScreenClientbound -> handleOpenScreen(frame)
            frame.id == registry.play.containerSetContentClientbound -> handleContainerSetContent(frame)
            frame.id == registry.play.containerSetSlotClientbound -> handleContainerSetSlot(frame)
            frame.id == registry.play.commandSuggestionsClientbound -> handleCommandSuggestions(frame)
            recordScreenTextIfPresent(frame) -> Unit
            isChatFrame(frame, registry.play) && recordTextIfPresent(frame, BotEventType.CHAT_RECEIVED) -> Unit
            isChatFrame(frame, registry.play) -> recordUnparsedChatFrame(frame)
            else -> transcript.record(
                BotEventType.PACKET_RECEIVED,
                scoreboard.handle(frame) ?: "packet ${frame.id}",
                frame.id,
            )
        }
    }

    private fun announcePlayerLoaded() {
        sendPlayPacket(registry.play.playerLoadedServerbound) {}
    }

    private fun requirePlayLogin() {
        check(awaitConnected(DEFAULT_CONNECTED_TIMEOUT)) {
            "Bot did not receive the play login packet within $DEFAULT_CONNECTED_TIMEOUT."
        }
    }

    private fun handlePlayLogin(frame: PacketFrame) {
        playerEntityId = frame.reader().readInt()
        transcript.record(BotEventType.CONNECTED, "Connected to $address as ${profile.name}.", frame.id)
        connectedLatch.countDown()
    }

    private fun handlePlayKeepAlive(frame: PacketFrame) {
        val keepAliveId = frame.reader().readLong()
        activeTransport.writeFrame(registry.play.keepAliveServerbound) {
            writeLong(keepAliveId)
        }
    }

    private fun handlePlayPing(frame: PacketFrame) {
        val pingId = frame.reader().readInt()
        transcript.record(BotEventType.PACKET_RECEIVED, "ping $pingId", frame.id)
    }

    private fun handlePlayDisconnect(frame: PacketFrame) {
        lastDisconnectReason = DisconnectParser.parse(frame.data)
        transcript.record(BotEventType.DISCONNECTED, lastDisconnectReason?.message.orEmpty(), frame.id)
        state = BotState.DISCONNECTED
        closeSocket()
        disconnectLatch.countDown()
    }

    private fun handleOpenScreen(frame: PacketFrame) {
        val reader = frame.reader()
        val containerId = reader.readVarInt()
        val menuType = reader.readVarInt()
        activeContainerId = containerId
        activeContainerStateId = 0
        transcript.record(
            BotEventType.PACKET_RECEIVED,
            "open_screen containerId=$containerId menuType=$menuType",
            frame.id,
        )
    }

    private fun handleContainerSetContent(frame: PacketFrame) {
        val reader = frame.reader()
        val containerId = reader.readVarInt()
        val stateId = reader.readVarInt()
        updateContainerState(containerId, stateId)
        transcript.record(
            BotEventType.PACKET_RECEIVED,
            "container_content containerId=$containerId stateId=$stateId",
            frame.id,
        )
    }

    private fun handleContainerSetSlot(frame: PacketFrame) {
        val reader = frame.reader()
        val containerId = reader.readByte()
        val stateId = reader.readVarInt()
        updateContainerState(containerId, stateId)
        transcript.record(
            BotEventType.PACKET_RECEIVED,
            "container_slot containerId=$containerId stateId=$stateId",
            frame.id,
        )
    }

    private fun handleCommandSuggestions(frame: PacketFrame) {
        val reader = frame.reader()
        val transactionId = reader.readVarInt()
        // Start and length of the input range the matches replace.
        reader.readVarInt()
        reader.readVarInt()
        val matches = List(reader.readVarInt()) {
            reader.readString().also {
                if (reader.readBoolean()) {
                    reader.readBinaryTag()
                }
            }
        }
        transcript.record(
            BotEventType.PACKET_RECEIVED,
            "command_suggestions id=$transactionId matches=$matches",
            frame.id,
        )
        pendingSuggestions[transactionId]?.complete(matches)
    }

    private fun updateContainerState(containerId: Int, stateId: Int) {
        if (
            activeContainerId == containerId ||
            activeContainerId == null && containerId > PLAYER_INVENTORY_CONTAINER_ID
        ) {
            activeContainerId = containerId
            activeContainerStateId = stateId
            containerOpenLatch.countDown()
        }
    }

    private fun handlePlayerPosition(frame: PacketFrame) {
        val reader = frame.reader()
        val teleportId = reader.readVarInt()
        val x = reader.readDouble()
        val y = reader.readDouble()
        val z = reader.readDouble()
        reader.readDouble()
        reader.readDouble()
        reader.readDouble()
        val yaw = reader.readFloat()
        val pitch = reader.readFloat()
        val flags = reader.readVarInt()
        val next = synchronized(movementLock) {
            currentLocation.copy(
                x = resolveTeleportCoordinate(currentLocation.x, x, flags, RELATIVE_X),
                y = resolveTeleportCoordinate(currentLocation.y, y, flags, RELATIVE_Y),
                z = resolveTeleportCoordinate(currentLocation.z, z, flags, RELATIVE_Z),
                yaw = resolveTeleportRotation(currentLocation.yaw, yaw, flags, RELATIVE_YAW),
                pitch = resolveTeleportRotation(currentLocation.pitch, pitch, flags, RELATIVE_PITCH),
            ).also { currentLocation = it }
        }
        transcript.record(
            BotEventType.PACKET_RECEIVED,
            "position_sync teleportId=$teleportId flags=$flags location=$next",
            frame.id,
        )
        activeTransport.writeFrame(registry.play.acceptTeleportationServerbound) {
            writeVarInt(teleportId)
            if (version >= MinecraftVersion.V26_3) {
                writeDouble(next.x)
                writeDouble(next.y)
                writeDouble(next.z)
                writeFloat(next.yaw)
                writeFloat(next.pitch)
            }
        }
        sendClientTickEnd()
        transcript.record(
            BotEventType.MOVEMENT_SENT,
            "accept_teleportation id=$teleportId location=$next",
            registry.play.acceptTeleportationServerbound,
        )
        if (awaitingRespawnPosition) {
            awaitingRespawnPosition = false
            awaitingRespawnChunk = true
            announceLoadedOnceChunkArrived()
        }
    }

    private fun handleLevelChunk(frame: PacketFrame) {
        transcript.record(BotEventType.PACKET_RECEIVED, "packet ${frame.id}", frame.id)
        if (awaitingRespawnPosition || awaitingRespawnChunk) {
            val reader = frame.reader()
            respawnChunks += reader.readInt() to reader.readInt()
            announceLoadedOnceChunkArrived()
        }
    }

    private fun announceLoadedOnceChunkArrived() {
        val here = currentLocation
        val chunk = floor(here.x / CHUNK_SIZE).toInt() to floor(here.z / CHUNK_SIZE).toInt()
        if (awaitingRespawnChunk && chunk in respawnChunks) {
            awaitingRespawnChunk = false
            respawnChunks.clear()
            announcePlayerLoaded()
            transcript.record(BotEventType.ACTION_SENT, "player_loaded", registry.play.playerLoadedServerbound)
        }
    }

    /**
     * The server restarts its 60-tick client-load timer before sending respawn and ignores movement until the
     * client reports loaded again. Like vanilla, the bot announces it only after acknowledging the position sync
     * that follows the respawn and receiving the chunk it stands in; reporting earlier lets it move into a chunk
     * the server is not ready for, and 1.21.11 then snaps it back.
     */
    private fun handleRespawn(frame: PacketFrame) {
        val reader = frame.reader()
        // Dimension type registry id, then the dimension key.
        reader.readVarInt()
        val dimension = reader.readString()
        awaitingRespawnPosition = true
        awaitingRespawnChunk = false
        respawnChunks.clear()
        transcript.record(BotEventType.PACKET_RECEIVED, "respawn dimension=$dimension", frame.id)
    }

    private fun recordScreenTextIfPresent(frame: PacketFrame): Boolean {
        val play = registry.play
        val type = when (frame.id) {
            play.actionBarClientbound -> BotEventType.ACTION_BAR_RECEIVED
            play.titleClientbound -> BotEventType.TITLE_RECEIVED
            play.subtitleClientbound -> BotEventType.SUBTITLE_RECEIVED
            // System chat ends with the overlay flag; overlay messages are shown in the action bar.
            play.systemChatClientbound ->
                BotEventType.ACTION_BAR_RECEIVED.takeIf { frame.data.lastOrNull() == OVERLAY_FLAG }
            else -> null
        }
        return type != null && recordTextIfPresent(frame, type)
    }

    private fun recordTextIfPresent(frame: PacketFrame, type: BotEventType): Boolean {
        val message = TextComponentDecoder.toPlainText(frame.data) ?: return false
        transcript.record(type, message, frame.id)
        return true
    }

    private fun recordUnparsedChatFrame(frame: PacketFrame) {
        val preview = frame.data.take(CHAT_PREVIEW_BYTES).joinToString(separator = " ") { byte ->
            byte.toUByte().toString(radix = HEX_RADIX).padStart(HEX_BYTE_WIDTH, '0')
        }
        transcript.record(
            BotEventType.PACKET_RECEIVED,
            "chat packet ${frame.id} bytes=$preview",
            frame.id,
        )
    }

    private fun moveFacing(forwardTicks: Int = 0, strafeTicks: Int = 0) {
        require(forwardTicks != 0 || strafeTicks != 0) { "Movement ticks cannot all be zero." }
        val yawRadians = Math.toRadians(currentLocation.yaw.toDouble())
        val forwardBlocks = forwardTicks.toDouble() * MOVEMENT_PER_TICK
        val strafeBlocks = strafeTicks.toDouble() * MOVEMENT_PER_TICK
        val forwardX = -sin(yawRadians)
        val forwardZ = cos(yawRadians)
        val strafeX = cos(yawRadians)
        val strafeZ = sin(yawRadians)
        move(
            xDelta = forwardX * forwardBlocks + strafeX * strafeBlocks,
            zDelta = forwardZ * forwardBlocks + strafeZ * strafeBlocks,
            inputFlags = movementInputFlags(forwardTicks, strafeTicks),
        )
    }

    private fun move(
        xDelta: Double = 0.0,
        yDelta: Double = 0.0,
        zDelta: Double = 0.0,
        onGround: Boolean = true,
        inputFlags: Int = INPUT_NONE,
    ) {
        val next = synchronized(movementLock) {
            currentLocation.copy(
                x = currentLocation.x + xDelta,
                y = currentLocation.y + yDelta,
                z = currentLocation.z + zDelta,
                onGround = onGround,
            ).also { currentLocation = it }
        }
        moveTo(next, inputFlags)
    }

    private fun moveTo(next: BotLocation, inputFlags: Int = INPUT_NONE) {
        synchronized(movementLock) {
            currentLocation = next
        }
        transcript.record(BotEventType.MOVEMENT_SENT, "move location=$next")
        if (inputFlags != INPUT_NONE) {
            sendPlayerInput(inputFlags)
            sendClientTickEnd()
        }
        sendPlayPacket(registry.play.playerPositionServerbound) {
            writeDouble(next.x)
            writeDouble(next.y)
            writeDouble(next.z)
            writeMovementFlags(next.onGround)
        }
        sendClientTickEnd()
        if (inputFlags != INPUT_NONE) {
            sendPlayerInput(INPUT_NONE)
            sendClientTickEnd()
        }
    }

    /** Sends [flags] plus the held flags, since the server reads a missing shift bit as releasing sneak. */
    private fun sendPlayerInput(flags: Int) {
        val held = synchronized(movementLock) { heldInputFlags }
        sendPlayPacket(registry.play.playerInputServerbound) {
            writeByte(held or flags)
        }
    }

    private fun sendClientTickEnd() {
        sendPlayPacket(registry.play.clientTickEndServerbound) {}
    }

    private fun sendPlayPacket(packetId: Int, block: PacketWriter.() -> Unit) {
        check(state == BotState.PLAY) { "Bot is not connected to play state." }
        activeTransport.writeFrame(packetId, block)
    }

    private fun refreshPlayersFromStatus() {
        val sample = latestStatus?.players?.sample.orEmpty()
        players.clear()
        players.addAll(sample)
    }

    private fun closeSocket() {
        runCatching { socket?.close() }
        socket = null
        transport = null
    }

    private fun nextSequence(): Int = sequence++

    private var sequence: Int = 1

    private enum class BotState {
        DISCONNECTED,
        CONNECTING,
        PLAY,
    }

    private companion object {
        private const val CONNECT_TIMEOUT_MILLIS = 5000
        private const val READ_TIMEOUT_MILLIS = 5000
        private val DEFAULT_CONNECTED_TIMEOUT: Duration = Duration.ofSeconds(30)
        private const val MAX_CHAT_LENGTH = 256
        private const val CHAT_PREVIEW_BYTES = 96
        private const val HEX_RADIX = 16
        private const val HEX_BYTE_WIDTH = 2
        private const val CHUNK_SIZE = 16.0
        private const val MOVEMENT_PER_TICK = 0.215
        private const val JUMP_DELTA = 0.42
        private const val RELATIVE_X = 0x01
        private const val RELATIVE_Y = 0x02
        private const val RELATIVE_Z = 0x04
        private const val RELATIVE_YAW = 0x08
        private const val RELATIVE_PITCH = 0x10
        private const val INTERACT_TYPE_INTERACT = 0
        private const val INTERACT_TYPE_ATTACK = 1
        private const val MAX_LOCALE_LENGTH = 16

        /** 26.1+ interaction location as an LpVec3; a zero vector encodes as one zero byte. */
        private const val ZERO_LP_VEC3 = 0
        private const val LEFT_MOUSE_BUTTON = 0
        private const val CONTAINER_CLICK_PICKUP = 0
        private const val CONTAINER_OPEN_TIMEOUT_MILLIS = 2000L
        private const val PLAYER_INVENTORY_CONTAINER_ID = 0
        private const val START_DESTROY_BLOCK = 0
        private const val STOP_DESTROY_BLOCK = 2
        private val HOTBAR_RANGE = 0..8
    }
}

/** Locale a bot reports unless told otherwise, matching an English vanilla client. */
public const val DEFAULT_LOCALE: String = "en_us"

private val Hand.protocolId: Int
    get() = when (this) {
        Hand.MAIN -> 0
        Hand.OFF -> 1
    }

private fun resolveTeleportCoordinate(current: Double, incoming: Double, flags: Int, flag: Int): Double =
    if (flags and flag == flag) current + incoming else incoming

private fun resolveTeleportRotation(current: Float, incoming: Float, flags: Int, flag: Int): Float =
    if (flags and flag == flag) current + incoming else incoming

private const val OVERLAY_FLAG: Byte = 1

private fun isChatFrame(frame: PacketFrame, playPackets: PlayPackets): Boolean =
    frame.id == playPackets.systemChatClientbound ||
        frame.id == playPackets.disguisedChatClientbound ||
        frame.id == playPackets.playerChatClientbound

private fun requirePositiveTicks(ticks: Int) {
    require(ticks > 0) { "Movement ticks must be positive." }
}

private fun requireContainerSlot(slot: Int, label: String) {
    require(slot >= 0) { "$label must be zero or greater." }
}
private fun movementInputFlags(forwardTicks: Int, strafeTicks: Int): Int {
    var flags = INPUT_NONE
    if (forwardTicks > 0) flags = flags or INPUT_FORWARD
    if (forwardTicks < 0) flags = flags or INPUT_BACKWARD
    if (strafeTicks < 0) flags = flags or INPUT_LEFT
    if (strafeTicks > 0) flags = flags or INPUT_RIGHT
    return flags
}

private fun PacketWriter.writeMovementFlags(onGround: Boolean) {
    writeByte(if (onGround) ON_GROUND_FLAG else 0)
}


private fun PacketWriter.writeEmptyLastSeenUpdate() {
    writeVarInt(0)
    writeBytes(ByteArray(LAST_SEEN_BITSET_BYTES))
    writeByte(LAST_SEEN_CHECKSUM_IGNORE)
}

private fun PacketWriter.writeEmptyHashedStack() {
    writeBoolean(false)
}

private const val INPUT_NONE = 0x00
private const val INPUT_FORWARD = 0x01
private const val INPUT_BACKWARD = 0x02
private const val INPUT_LEFT = 0x04
private const val INPUT_RIGHT = 0x08
private const val INPUT_JUMP = 0x10
private const val INPUT_SHIFT = 0x20
private const val ON_GROUND_FLAG = 0x01
private const val LAST_SEEN_BITSET_BYTES = 3
private const val LAST_SEEN_CHECKSUM_IGNORE = 0
