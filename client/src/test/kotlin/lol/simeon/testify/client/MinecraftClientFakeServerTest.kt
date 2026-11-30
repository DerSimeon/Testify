package lol.simeon.testify.client

import java.net.Socket
import java.nio.charset.StandardCharsets
import java.time.Duration
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import lol.simeon.testify.client.bot.DEFAULT_LOCALE
import lol.simeon.testify.client.bot.MinecraftBot
import lol.simeon.testify.core.bot.BotEventType
import lol.simeon.testify.core.model.BlockFace
import lol.simeon.testify.core.model.BlockPosition
import lol.simeon.testify.core.model.BotLocation
import lol.simeon.testify.core.model.BotProfile
import lol.simeon.testify.core.model.Hand
import lol.simeon.testify.core.model.MinecraftVersion
import lol.simeon.testify.core.model.ServerAddress
import lol.simeon.testify.protocol.codec.PacketReader
import lol.simeon.testify.protocol.exception.ServerDisconnectException
import lol.simeon.testify.protocol.exception.UnsupportedOnlineModeException
import lol.simeon.testify.protocol.registry.ConfigurationPackets
import lol.simeon.testify.protocol.registry.LoginPackets
import lol.simeon.testify.protocol.registry.ProtocolRegistry
import lol.simeon.testify.protocol.registry.StatusPackets
import lol.simeon.testify.protocol.status.NEXT_STATE_LOGIN
import lol.simeon.testify.protocol.status.NEXT_STATE_STATUS
import lol.simeon.testify.protocol.transport.PacketTransport

@Suppress("LargeClass")
class MinecraftClientFakeServerTest {
    @Test
    fun `status reads motd version and players`() {
        FakeMinecraftServer(::handleStatusConnection).use { server ->
            val response = MinecraftClient().status(server.address, MinecraftVersion.V1_21_11)

            assertEquals("1.21.11", response.version.name)
            assertEquals("Test server", response.description)
            assertEquals(1, response.players.online)
        }
    }

    @Test
    fun `bot reports login disconnect reason`() {
        FakeMinecraftServer(
            ::handleStatusConnection,
            { socket -> handleLoginDisconnect(socket, "Maintenance") },
        ).use { server ->
            val bot = MinecraftClient().bot(server.address, MinecraftVersion.V1_21_11, BotProfile("TestBot"))

            val failure = assertFailsWith<ServerDisconnectException> { bot.connect() }

            assertEquals("Maintenance", failure.reason.message)
            assertEquals("Maintenance", bot.lastDisconnectReason?.message)
        }
    }

    @Test
    fun `bot rejects online mode encryption requests`() {
        FakeMinecraftServer(
            ::handleStatusConnection,
            ::handleOnlineModeRequest,
        ).use { server ->
            val bot = MinecraftClient().bot(server.address, MinecraftVersion.V1_21_11, BotProfile("OfflineBot"))

            assertFailsWith<UnsupportedOnlineModeException> { bot.connect() }
        }
    }

    @Test
    fun `bot ignores configuration packets that reuse login encryption id`() {
        FakeMinecraftServer(
            ::handleStatusConnection,
            ::handleConfigurationPacketWithLoginEncryptionId,
        ).use { server ->
            val bot = MinecraftClient().bot(server.address, MinecraftVersion.V1_21_11, BotProfile("ConfigBot"))

            bot.connect()

            assertEquals(null, bot.lastDisconnectReason)
            bot.close()
        }
    }

    @Test
    fun `bot answers configuration keepalive ping and known packs`() {
        listOf(MinecraftVersion.V1_21_11, MinecraftVersion.V26_3).forEach { version ->
            FakeMinecraftServer(
                ::handleStatusConnection,
                { socket -> handleConfigurationNegotiation(socket, version) },
            ).use { server ->
                val bot = MinecraftClient().bot(server.address, version, BotProfile("ConfigBot"))

                bot.connect()

                assertEquals(null, bot.lastDisconnectReason, "Configuration for ${version.id}")
                bot.close()
            }
        }
    }

    @Test
    fun `bot connects and sends player command packet`() {
        val command = AtomicReference<String>()
        val commandSeen = CountDownLatch(1)
        FakeMinecraftServer(
            ::handleStatusConnection,
            { socket -> handleLoginSuccessAndCommand(socket, command, commandSeen) },
        ).use { server ->
            val bot = MinecraftClient().bot(server.address, MinecraftVersion.V1_21_11, BotProfile("CmdBot"))

            bot.connect()
            assertTrue(bot.awaitConnected(Duration.ofMillis(50)))
            assertTrue(bot.isConnected)
            bot.command("plugins")

            assertEquals(true, commandSeen.await(5, TimeUnit.SECONDS))
            assertEquals("plugins", command.get())
            bot.disconnect()
            assertEquals(false, bot.isConnected)
        }
    }

    @Test
    fun `bot records received chat in transcript`() {
        FakeMinecraftServer(
            ::handleStatusConnection,
            ::handleLoginSuccessAndChat,
        ).use { server ->
            val bot = MinecraftClient().bot(server.address, MinecraftVersion.V1_21_11, BotProfile("ChatBot"))

            bot.connect()

            assertTrue(waitUntilTranscriptContains(bot, "Reward granted"))
            assertEquals(listOf("Reward granted"), bot.transcript.messages(BotEventType.CHAT_RECEIVED))
            bot.close()
        }
    }

    @Test
    fun `bot records binary system chat in transcript`() {
        FakeMinecraftServer(
            ::handleStatusConnection,
            ::handleLoginSuccessAndBinaryChat,
        ).use { server ->
            val bot = MinecraftClient().bot(server.address, MinecraftVersion.V1_21_11, BotProfile("BinaryChatBot"))

            bot.connect()

            assertTrue(waitUntilTranscriptContains(bot, "You received a warning"))
            assertEquals(listOf("You received a warning"), bot.transcript.messages(BotEventType.CHAT_RECEIVED))
            bot.close()
        }
    }

    @Test
    fun `bot records play disconnect reason`() {
        FakeMinecraftServer(
            ::handleStatusConnection,
            ::handleLoginSuccessAndPlayDisconnect,
        ).use { server ->
            val bot = MinecraftClient().bot(server.address, MinecraftVersion.V1_21_11, BotProfile("KickBot"))

            bot.connect()

            val disconnect = bot.awaitDisconnect(Duration.ofSeconds(5))
            assertEquals("Restarting", disconnect?.message)
        }
    }

    @Test
    fun `bot records binary play disconnect reason`() {
        FakeMinecraftServer(
            ::handleStatusConnection,
            ::handleLoginSuccessAndBinaryPlayDisconnect,
        ).use { server ->
            val bot = MinecraftClient().bot(server.address, MinecraftVersion.V1_21_11, BotProfile("BinaryKickBot"))

            bot.connect()

            val disconnect = bot.awaitDisconnect(Duration.ofSeconds(5))
            assertEquals("You were kicked", disconnect?.message)
        }
    }

    @Test
    fun `bot applies player position synchronization and accepts teleport`() {
        val teleportAccepted = AtomicReference<Int>()
        val teleportSeen = CountDownLatch(1)
        FakeMinecraftServer(
            ::handleStatusConnection,
            { socket -> handleLoginSuccessAndTeleport(socket, teleportAccepted, teleportSeen) },
        ).use { server ->
            val bot = MinecraftClient().bot(server.address, MinecraftVersion.V1_21_11, BotProfile("MoveBot"))

            bot.connect()

            assertEquals(true, teleportSeen.await(5, TimeUnit.SECONDS))
            assertEquals(TELEPORT_ID, teleportAccepted.get())
            assertLocation(bot.location, x = 10.0, y = 64.0, z = -5.0)
            assertEquals(180f, bot.location.yaw)
            assertEquals(15f, bot.location.pitch)
            assertTrue(bot.transcript.containsMessage(BotEventType.PACKET_RECEIVED, "position_sync"))
            assertTrue(waitUntilTranscriptContains(bot, BotEventType.MOVEMENT_SENT, "accept_teleportation"))

            bot.close()
        }
    }

    @Test
    fun `bot announces player loaded after a respawn only once the chunk it stands in has arrived`() {
        listOf(MinecraftVersion.V1_21_11, MinecraftVersion.V26_3).forEach { version ->
            assertLoadedAfterChunk(version, chunkBeforePosition = false)
            assertLoadedAfterChunk(version, chunkBeforePosition = true)
        }
    }

    private fun assertLoadedAfterChunk(version: MinecraftVersion, chunkBeforePosition: Boolean) {
        val case = "${version.id}, chunk before position sync: $chunkBeforePosition"
        val play = ProtocolRegistry.forVersion(version).play
        val packetIds = AtomicReference<List<Int>>()
        val packetsSeen = CountDownLatch(1)
        FakeMinecraftServer(
            ::handleStatusConnection,
            { socket -> handleRespawnAndTeleport(socket, version, chunkBeforePosition, packetIds, packetsSeen) },
        ).use { server ->
            val bot = MinecraftClient().bot(server.address, version, BotProfile("RespawnBot"))

            bot.connect()

            assertEquals(true, packetsSeen.await(5, TimeUnit.SECONDS), "Packets for $case")
            val acknowledgement = listOf(play.acceptTeleportationServerbound, play.clientTickEndServerbound)
            // The keep alive reply marks that the bot handled the other chunk without reporting loaded.
            val waiting = if (chunkBeforePosition) emptyList() else listOf(play.keepAliveServerbound)
            val expected = acknowledgement + waiting + play.playerLoadedServerbound
            assertEquals(expected, packetIds.get(), "Respawn packets for $case")
            val respawn = "respawn dimension=minecraft:the_nether"
            assertTrue(bot.transcript.containsMessage(BotEventType.PACKET_RECEIVED, respawn))
            assertTrue(waitUntilTranscriptContains(bot, BotEventType.ACTION_SENT, "player_loaded"))
            bot.close()
        }
    }

    @Test
    fun `bot uses 26_3 teleport acknowledgement and entity interaction layouts`() {
        val acknowledged = AtomicReference<BotLocation>()
        val interaction = AtomicReference<List<Any>>()
        val teleportSeen = CountDownLatch(1)
        val interactionSeen = CountDownLatch(1)
        FakeMinecraftServer(
            ::handleStatusConnection,
            { socket ->
                handleTeleportAndInteract(
                    socket,
                    MinecraftVersion.V26_3,
                    { ack, _ ->
                        acknowledged.set(
                            BotLocation(
                                x = ack.readDouble(),
                                y = ack.readDouble(),
                                z = ack.readDouble(),
                                yaw = ack.readFloat(),
                                pitch = ack.readFloat(),
                            ),
                        )
                    },
                    interaction,
                    teleportSeen,
                    interactionSeen,
                )
            },
        ).use { server ->
            val bot = MinecraftClient().bot(server.address, MinecraftVersion.V26_3, BotProfile("ModernBot"))

            bot.connect()
            assertEquals(true, teleportSeen.await(5, TimeUnit.SECONDS))
            bot.interactEntity(entityId = 42, hand = Hand.OFF, sneaking = true)

            assertEquals(true, interactionSeen.await(5, TimeUnit.SECONDS))
            assertEquals(BotLocation(x = 10.0, y = 64.0, z = -5.0, yaw = 180f, pitch = 15f), acknowledged.get())
            assertEquals(listOf<Any>(42, 1, 0, true), interaction.get())

            bot.close()
        }
    }

    @Test
    fun `bot uses 26_1 entity interaction layout with plain teleport acknowledgement on 26_2`() {
        val acknowledgedPayload = AtomicReference<Int>()
        val interaction = AtomicReference<List<Any>>()
        val teleportSeen = CountDownLatch(1)
        val interactionSeen = CountDownLatch(1)
        FakeMinecraftServer(
            ::handleStatusConnection,
            { socket ->
                handleTeleportAndInteract(
                    socket,
                    MinecraftVersion.V26_2,
                    { _, frameSize -> acknowledgedPayload.set(frameSize) },
                    interaction,
                    teleportSeen,
                    interactionSeen,
                )
            },
        ).use { server ->
            val bot = MinecraftClient().bot(server.address, MinecraftVersion.V26_2, BotProfile("ModernBot"))

            bot.connect()
            assertEquals(true, teleportSeen.await(5, TimeUnit.SECONDS))
            bot.interactEntity(entityId = 42, hand = Hand.OFF, sneaking = true)

            assertEquals(true, interactionSeen.await(5, TimeUnit.SECONDS))
            assertEquals(1, acknowledgedPayload.get(), "Only the one-byte teleport id")
            assertEquals(listOf<Any>(42, 1, 0, true), interaction.get())

            bot.close()
        }
    }

    @Test
    fun `bot sends swing packets with the hand before 26_3`() {
        listOf(MinecraftVersion.V1_21_11, MinecraftVersion.V26_2).forEach { version ->
            val play = ProtocolRegistry.forVersion(version).play
            val frames = connectAndRecord(version) { bot ->
                bot.swing()
                bot.swing(Hand.OFF)
            }

            assertEquals(
                listOf(
                    play.chatCommandServerbound to "before",
                    play.swingServerbound to "00",
                    play.clientTickEndServerbound to "",
                    play.swingServerbound to "01",
                    play.clientTickEndServerbound to "",
                    play.chatCommandServerbound to "after",
                ),
                frames.first,
                "Swing packets for ${version.id}",
            )
            assertEquals(
                listOf("before", "swing main", "swing off", "after"),
                frames.second,
                "Swing transcript for ${version.id}",
            )
        }
    }

    @Test
    fun `bot sends payload-less punch packet as swing on 26_3`() {
        val play = ProtocolRegistry.forVersion(MinecraftVersion.V26_3).play
        val frames = connectAndRecord(MinecraftVersion.V26_3) { bot ->
            bot.swing()
            assertFailsWith<IllegalArgumentException> { bot.swing(Hand.OFF) }
        }

        assertEquals(
            listOf(
                play.chatCommandServerbound to "before",
                play.swingServerbound to "",
                play.clientTickEndServerbound to "",
                play.chatCommandServerbound to "after",
            ),
            frames.first,
        )
        assertEquals(listOf("before", "swing main", "after"), frames.second)
    }

    @Test
    fun `bot attacks with the interact action before 26_1 and the attack packet after`() {
        MinecraftVersion.entries.forEach { version ->
            val play = ProtocolRegistry.forVersion(version).play
            val frames = connectAndRecord(version) { bot ->
                assertEquals(FAKE_PLAYER_ENTITY_ID, bot.entityId)
                bot.attack(42)
                bot.setSneaking(true)
                bot.attack(bot)
            }

            val swing = if (version >= MinecraftVersion.V26_3) "" else "00"
            // 1234 encodes as the VarInt d209.
            val attacks = if (version < MinecraftVersion.V26_1_1) {
                listOf(play.interactServerbound to "2a0100", play.interactServerbound to "d2090101")
            } else {
                listOf(play.attackServerbound!! to "2a", play.attackServerbound!! to "d209")
            }
            assertEquals(
                attacks,
                frames.first.filter { (id, _) -> id == play.interactServerbound || id == play.attackServerbound },
                "Attack packets for ${version.id}",
            )
            assertEquals(2, frames.first.count { (id, payload) -> id == play.swingServerbound && payload == swing })
            assertTrue("attack 42" in frames.second && "attack $FAKE_PLAYER_ENTITY_ID" in frames.second)
        }
    }

    @Test
    fun `bot sends its client locale in client information`() {
        listOf(DEFAULT_LOCALE, "de_de").forEach { locale ->
            val sent = AtomicReference<String>()
            FakeMinecraftServer(
                ::handleStatusConnection,
                { socket ->
                    socket.use {
                        val transport = PacketTransport(it.getInputStream(), it.getOutputStream())
                        completeConfiguration(transport, "LocaleBot") { info -> sent.set(info.readString()) }
                        TimeUnit.MILLISECONDS.sleep(300)
                    }
                },
            ).use { server ->
                val profile = BotProfile("LocaleBot")
                val bot = if (locale == DEFAULT_LOCALE) {
                    MinecraftClient().bot(server.address, MinecraftVersion.V1_21_11, profile)
                } else {
                    MinecraftClient().bot(server.address, MinecraftVersion.V1_21_11, profile, locale)
                }
                bot.connect()
                assertEquals(locale, sent.get())
                bot.close()
            }
        }
        assertFailsWith<IllegalArgumentException> {
            MinecraftClient().bot(ServerAddress("127.0.0.1"), MinecraftVersion.V1_21_11, BotProfile("LocaleBot"), "")
        }
    }

    @Test
    fun `bot keeps sneaking in player input while walking and jumping`() {
        MinecraftVersion.entries.forEach { version ->
            val play = ProtocolRegistry.forVersion(version).play
            val frames = connectAndRecord(version) { bot ->
                bot.setSneaking(true)
                bot.walkForward()
                bot.jump()
                bot.setSneaking(false)
                bot.walkForward()
            }

            // 0x20 shift, 0x01 forward, 0x10 jump: every movement input keeps shift until setSneaking(false).
            assertEquals(
                listOf("20", "21", "20", "30", "20", "00", "01", "00"),
                frames.first.filter { (id, _) -> id == play.playerInputServerbound }.map { (_, payload) -> payload },
                "Player input bytes for ${version.id}",
            )
        }
    }

    /**
     * Sends `/before`, runs [actions], then sends `/after`, and returns the packets the fake server
     * read as (id, payload) pairs plus the bot's command and action transcript.
     */
    private fun connectAndRecord(
        version: MinecraftVersion,
        actions: (MinecraftBot) -> Unit,
    ): Pair<List<Pair<Int, String>>, List<String>> {
        val packets = AtomicReference<List<Pair<Int, String>>>()
        val packetsSeen = CountDownLatch(1)
        FakeMinecraftServer(
            ::handleStatusConnection,
            { socket ->
                socket.use {
                    val transport = PacketTransport(it.getInputStream(), it.getOutputStream())
                    completeConfiguration(transport, "SwingBot", version)
                    val commandId = ProtocolRegistry.forVersion(version).play.chatCommandServerbound
                    val read = mutableListOf<Pair<Int, String>>()
                    while (read.lastOrNull()?.second != "after") {
                        val frame = transport.readFrame()
                        val payload = if (frame.id == commandId) {
                            frame.reader().readString()
                        } else {
                            frame.data.joinToString("") { byte -> "%02x".format(byte) }
                        }
                        read += frame.id to payload
                    }
                    packets.set(read)
                    packetsSeen.countDown()
                }
            },
        ).use { server ->
            val bot = MinecraftClient().bot(server.address, version, BotProfile("SwingBot"))
            bot.connect()
            bot.command("before")
            actions(bot)
            bot.command("after")

            assertEquals(true, packetsSeen.await(5, TimeUnit.SECONDS))
            val transcript = bot.transcript.events
                .filter { event -> event.type == BotEventType.COMMAND_SENT || event.type == BotEventType.ACTION_SENT }
                .map { event -> event.message }
            bot.close()
            return packets.get() to transcript
        }
    }

    @Test
    fun `bot sends chat movement and interaction packets`() {
        val packetIds = AtomicReference<List<Int>>()
        val chatMessage = AtomicReference<String>()
        val movements = AtomicReference<List<BotLocation>>()
        // The player_rotation packet, then the rotation carried by use_item.
        val rotations = AtomicReference<List<BotLocation>>()
        val blockActions = AtomicReference<List<BlockAction>>()
        val packetsSeen = CountDownLatch(1)
        FakeMinecraftServer(
            ::handleStatusConnection,
            { socket ->
                handleLoginSuccessAndActions(
                    socket,
                    packetIds,
                    chatMessage,
                    movements,
                    rotations,
                    blockActions,
                    packetsSeen,
                )
            },
        ).use { server ->
            val bot = MinecraftClient().bot(server.address, MinecraftVersion.V1_21_11, BotProfile("ActionBot"))

            bot.connect()
            bot.chat("hello from bot")
            bot.walkForward(ticks = 2)
            bot.walkBackward()
            bot.strafeLeft()
            bot.strafeRight(ticks = 3)
            bot.jump()
            bot.setSneaking(true)
            bot.setSneaking(false)
            bot.look(yaw = 90f, pitch = 20f)
            bot.selectHotbarSlot(2)
            bot.useHeldItem(Hand.OFF)
            bot.interactBlock(BlockPosition(3, 64, 5), BlockFace.NORTH, Hand.MAIN)
            bot.placeBlock(BlockPosition(4, 64, 5), BlockFace.UP, Hand.OFF)
            bot.breakBlock(BlockPosition(4, 64, 5), BlockFace.UP)
            bot.interactEntity(entityId = 42, hand = Hand.MAIN, sneaking = true)

            assertEquals(true, packetsSeen.await(5, TimeUnit.SECONDS))
            assertEquals("hello from bot", chatMessage.get())
            assertEquals(expectedActionPacketIds(), packetIds.get())
            assertMovementSequence(movements.get())
            assertLocation(bot.location, x = 0.43, y = 0.0, z = 0.215)
            assertEquals(90f, bot.location.yaw)
            assertEquals(20f, bot.location.pitch)
            assertEquals(List(2) { BotLocation(yaw = 90f, pitch = 20f) }, rotations.get())
            assertEquals(
                listOf(
                    BlockAction(START_DESTROY_BLOCK, BlockPosition(4, 64, 5), BlockFace.UP),
                    BlockAction(STOP_DESTROY_BLOCK, BlockPosition(4, 64, 5), BlockFace.UP),
                ),
                blockActions.get(),
            )
            assertEquals(2, bot.selectedHotbarSlot)
            assertEquals(1, bot.connectedPlayers.size)

            bot.close()
        }
    }

    @Test
    fun `bot opens chest and moves items with container click packets`() {
        val clicks = AtomicReference<List<ContainerClick>>()
        val clicksSeen = CountDownLatch(1)
        FakeMinecraftServer(
            ::handleStatusConnection,
            { socket -> handleLoginSuccessAndChest(socket, clicks, clicksSeen) },
        ).use { server ->
            val bot = MinecraftClient().bot(server.address, MinecraftVersion.V1_21_11, BotProfile("ChestBot"))

            bot.connect()
            bot.openChest(BlockPosition(8, 64, 8), BlockFace.UP)
            bot.placeItemInChest(chestSlot = 0, playerInventorySlot = 54)
            bot.takeItemFromChest(chestSlot = 0, playerInventorySlot = 55)

            assertEquals(true, clicksSeen.await(5, TimeUnit.SECONDS))
            assertEquals(
                listOf(
                    ContainerClick(
                        CHEST_CONTAINER_ID,
                        CHEST_CONTAINER_STATE_ID,
                        54,
                        LEFT_MOUSE_BUTTON,
                        CONTAINER_CLICK_PICKUP,
                    ),
                    ContainerClick(
                        CHEST_CONTAINER_ID,
                        CHEST_CONTAINER_STATE_ID,
                        0,
                        LEFT_MOUSE_BUTTON,
                        CONTAINER_CLICK_PICKUP,
                    ),
                    ContainerClick(
                        CHEST_CONTAINER_ID,
                        CHEST_CONTAINER_STATE_ID,
                        0,
                        LEFT_MOUSE_BUTTON,
                        CONTAINER_CLICK_PICKUP,
                    ),
                    ContainerClick(
                        CHEST_CONTAINER_ID,
                        CHEST_CONTAINER_STATE_ID,
                        55,
                        LEFT_MOUSE_BUTTON,
                        CONTAINER_CLICK_PICKUP,
                    ),
                ),
                clicks.get(),
            )
            bot.close()
        }
    }

    @Test
    fun `bot tab completes commands and times out without a response`() {
        val requests = AtomicReference<List<String>>()
        FakeMinecraftServer(
            ::handleStatusConnection,
            { socket -> handleLoginSuccessAndSuggestions(socket, requests) },
        ).use { server ->
            val bot = MinecraftClient().bot(server.address, MinecraftVersion.V26_3, BotProfile("TabBot"))

            bot.connect()

            assertEquals(listOf("create", "remove"), bot.tabComplete("/wayfarer "))
            val failure = assertFailsWith<IllegalStateException> {
                bot.tabComplete("/recorder ", Duration.ofMillis(200))
            }
            assertTrue(failure.message.orEmpty().contains("\"/recorder \""))
            assertEquals(listOf("/wayfarer ", "/recorder "), requests.get())
            assertTrue(bot.transcript.containsMessage(BotEventType.ACTION_SENT, "tab_complete id=1 text=/wayfarer "))
            assertTrue(
                bot.transcript.containsMessage(
                    BotEventType.PACKET_RECEIVED,
                    "command_suggestions id=1 matches=[create, remove]",
                ),
            )
            bot.close()
        }
    }

    private fun handleStatusConnection(socket: Socket) {
        socket.use {
            val transport = PacketTransport(it.getInputStream(), it.getOutputStream())
            val handshake = transport.readFrame()
            assertEquals(StatusPackets.HANDSHAKE_SERVERBOUND, handshake.id)
            val reader = handshake.reader()
            reader.readVarInt()
            reader.readString()
            reader.readShort()
            assertEquals(NEXT_STATE_STATUS, reader.readVarInt())
            assertEquals(StatusPackets.STATUS_REQUEST_SERVERBOUND, transport.readFrame().id)
            transport.writeFrame(StatusPackets.STATUS_RESPONSE_CLIENTBOUND) {
                writeString(
                    """
                    {
                      "version":{"name":"1.21.11","protocol":774},
                      "players":{"max":20,"online":1,"sample":[{"name":"Player","id":"${UUID.randomUUID()}"}]},
                      "description":{"text":"Test server"}
                    }
                    """.trimIndent(),
                )
            }
            val ping = transport.readFrame()
            assertEquals(StatusPackets.PING_REQUEST_SERVERBOUND, ping.id)
            transport.writeFrame(StatusPackets.PONG_RESPONSE_CLIENTBOUND) {
                writeLong(ping.reader().readLong())
            }
        }
    }

    private fun handleLoginDisconnect(socket: Socket, reason: String) {
        socket.use {
            val transport = PacketTransport(it.getInputStream(), it.getOutputStream())
            readLoginStart(transport)
            transport.writeFrame(LoginPackets.DISCONNECT_CLIENTBOUND) {
                writeString("""{"text":"$reason"}""")
            }
        }
    }

    private fun handleOnlineModeRequest(socket: Socket) {
        socket.use {
            val transport = PacketTransport(it.getInputStream(), it.getOutputStream())
            readLoginStart(transport)
            transport.writeFrame(LoginPackets.ENCRYPTION_REQUEST_CLIENTBOUND)
        }
    }

    private fun handleConfigurationPacketWithLoginEncryptionId(socket: Socket) {
        socket.use {
            val transport = PacketTransport(it.getInputStream(), it.getOutputStream())
            readLoginStart(transport)
            transport.writeFrame(LoginPackets.LOGIN_SUCCESS_CLIENTBOUND) {
                writeUuid(UUID.randomUUID())
                writeString("ConfigBot")
                writeVarInt(0)
            }
            assertEquals(LoginPackets.LOGIN_ACKNOWLEDGED_SERVERBOUND, transport.readFrame().id)
            assertEquals(ConfigurationPackets.CLIENT_INFORMATION_SERVERBOUND, transport.readFrame().id)
            transport.writeFrame(LoginPackets.ENCRYPTION_REQUEST_CLIENTBOUND)
            transport.writeFrame(ConfigurationPackets.FINISH_CONFIGURATION_CLIENTBOUND)
            assertEquals(ConfigurationPackets.FINISH_CONFIGURATION_SERVERBOUND, transport.readFrame().id)
            writePlayLogin(transport)
            assertPlayerLoaded(transport)
        }
    }

    private fun handleConfigurationNegotiation(socket: Socket, version: MinecraftVersion) {
        socket.use {
            val transport = PacketTransport(it.getInputStream(), it.getOutputStream())
            readLoginStart(transport)
            transport.writeFrame(LoginPackets.LOGIN_SUCCESS_CLIENTBOUND) {
                writeUuid(UUID.randomUUID())
                writeString("ConfigBot")
                writeVarInt(0)
            }
            assertEquals(LoginPackets.LOGIN_ACKNOWLEDGED_SERVERBOUND, transport.readFrame().id)
            assertEquals(ConfigurationPackets.CLIENT_INFORMATION_SERVERBOUND, transport.readFrame().id)
            transport.writeFrame(ConfigurationPackets.KEEP_ALIVE_CLIENTBOUND) {
                writeLong(CONFIGURATION_KEEP_ALIVE_ID)
            }
            val keepAlive = transport.readFrame()
            assertEquals(ConfigurationPackets.KEEP_ALIVE_SERVERBOUND, keepAlive.id)
            assertEquals(CONFIGURATION_KEEP_ALIVE_ID, keepAlive.reader().readLong())
            transport.writeFrame(
                ConfigurationPackets.selectKnownPacksClientbound(version),
                ::writeKnownPackSelection,
            )
            val selectedPacks = transport.readFrame()
            assertEquals(ConfigurationPackets.SELECT_KNOWN_PACKS_SERVERBOUND, selectedPacks.id)
            assertKnownPackSelection(selectedPacks)
            transport.writeFrame(ConfigurationPackets.FINISH_CONFIGURATION_CLIENTBOUND)
            assertEquals(ConfigurationPackets.FINISH_CONFIGURATION_SERVERBOUND, transport.readFrame().id)
            writePlayLogin(transport, version)
            assertPlayerLoaded(transport, version)
        }
    }

    private fun handleLoginSuccessAndCommand(
        socket: Socket,
        command: AtomicReference<String>,
        commandSeen: CountDownLatch,
    ) {
        socket.use {
            val transport = PacketTransport(it.getInputStream(), it.getOutputStream())
            readLoginStart(transport)
            transport.writeFrame(LoginPackets.LOGIN_SUCCESS_CLIENTBOUND) {
                writeUuid(UUID.randomUUID())
                writeString("CmdBot")
                writeVarInt(0)
            }
            assertEquals(LoginPackets.LOGIN_ACKNOWLEDGED_SERVERBOUND, transport.readFrame().id)
            assertEquals(ConfigurationPackets.CLIENT_INFORMATION_SERVERBOUND, transport.readFrame().id)
            transport.writeFrame(ConfigurationPackets.FINISH_CONFIGURATION_CLIENTBOUND)
            assertEquals(ConfigurationPackets.FINISH_CONFIGURATION_SERVERBOUND, transport.readFrame().id)
            writePlayLogin(transport)
            assertPlayerLoaded(transport)
            val commandFrame = transport.readFrame()
            command.set(PacketReader(commandFrame.data).readString())
            commandSeen.countDown()
        }
    }

    private fun handleLoginSuccessAndChat(socket: Socket) {
        socket.use {
            val transport = PacketTransport(it.getInputStream(), it.getOutputStream())
            completeConfiguration(transport, "ChatBot")
            transport.writeFrame(ProtocolRegistry.forVersion(MinecraftVersion.V1_21_11).play.systemChatClientbound) {
                writeString("""{"text":"Reward granted"}""")
            }
            TimeUnit.MILLISECONDS.sleep(100)
        }
    }

    private fun handleLoginSuccessAndBinaryChat(socket: Socket) {
        socket.use {
            val transport = PacketTransport(it.getInputStream(), it.getOutputStream())
            completeConfiguration(transport, "BinaryChatBot")
            transport.writeFrame(ProtocolRegistry.forVersion(MinecraftVersion.V1_21_11).play.systemChatClientbound) {
                writeBytes(binaryStringComponent("You received a warning"))
                writeBoolean(false)
            }
            TimeUnit.MILLISECONDS.sleep(100)
        }
    }

    @Test
    fun `bot records action bar title and subtitle text separately from chat`() {
        listOf(MinecraftVersion.V1_21_11, MinecraftVersion.V26_2, MinecraftVersion.V26_3).forEach { version ->
            FakeMinecraftServer(
                ::handleStatusConnection,
                { socket -> handleLoginSuccessAndScreenText(socket, version) },
            ).use { server ->
                val bot = MinecraftClient().bot(server.address, version, BotProfile("TitleBot"))

                bot.connect()

                assertTrue(waitUntilTranscriptContains(bot, BotEventType.CHAT_RECEIVED, "plain chat"))
                val transcript = bot.transcript
                assertEquals(
                    listOf("bar text", "overlay text"),
                    transcript.messages(BotEventType.ACTION_BAR_RECEIVED),
                    version.id,
                )
                assertEquals(listOf("big title"), transcript.messages(BotEventType.TITLE_RECEIVED), version.id)
                assertEquals(listOf("small title"), transcript.messages(BotEventType.SUBTITLE_RECEIVED), version.id)
                assertEquals(listOf("plain chat"), transcript.messages(BotEventType.CHAT_RECEIVED), version.id)
                bot.close()
            }
        }
    }

    private fun handleLoginSuccessAndScreenText(socket: Socket, version: MinecraftVersion) {
        socket.use {
            val transport = PacketTransport(it.getInputStream(), it.getOutputStream())
            completeConfiguration(transport, "TitleBot", version)
            val play = ProtocolRegistry.forVersion(version).play
            listOf(
                play.actionBarClientbound to "bar text",
                play.titleClientbound to "big title",
                play.subtitleClientbound to "small title",
            ).forEach { (packetId, text) ->
                transport.writeFrame(packetId) { writeBytes(binaryStringComponent(text)) }
            }
            listOf("overlay text" to true, "plain chat" to false).forEach { (text, overlay) ->
                transport.writeFrame(play.systemChatClientbound) {
                    writeBytes(binaryStringComponent(text))
                    writeBoolean(overlay)
                }
            }
            TimeUnit.MILLISECONDS.sleep(100)
        }
    }

    private fun handleLoginSuccessAndPlayDisconnect(socket: Socket) {
        socket.use {
            val transport = PacketTransport(it.getInputStream(), it.getOutputStream())
            completeConfiguration(transport, "KickBot")
            transport.writeFrame(ProtocolRegistry.forVersion(MinecraftVersion.V1_21_11).play.disconnectClientbound) {
                writeString("""{"text":"Restarting"}""")
            }
            TimeUnit.MILLISECONDS.sleep(100)
        }
    }

    private fun handleLoginSuccessAndBinaryPlayDisconnect(socket: Socket) {
        socket.use {
            val transport = PacketTransport(it.getInputStream(), it.getOutputStream())
            completeConfiguration(transport, "BinaryKickBot")
            transport.writeFrame(ProtocolRegistry.forVersion(MinecraftVersion.V1_21_11).play.disconnectClientbound) {
                writeBytes(binaryStringComponent("You were kicked"))
            }
            TimeUnit.MILLISECONDS.sleep(100)
        }
    }

    private fun handleLoginSuccessAndTeleport(
        socket: Socket,
        teleportAccepted: AtomicReference<Int>,
        teleportSeen: CountDownLatch,
    ) {
        socket.use {
            val transport = PacketTransport(it.getInputStream(), it.getOutputStream())
            completeConfiguration(transport, "MoveBot")
            val play = ProtocolRegistry.forVersion(MinecraftVersion.V1_21_11).play
            transport.writeFrame(play.playerPositionClientbound) {
                writeVarInt(TELEPORT_ID)
                writeDouble(10.0)
                writeDouble(64.0)
                writeDouble(-5.0)
                writeDouble(0.0)
                writeDouble(0.0)
                writeDouble(0.0)
                writeFloat(180f)
                writeFloat(15f)
                writeVarInt(0)
            }
            val ack = transport.readFrame()
            assertEquals(play.acceptTeleportationServerbound, ack.id)
            teleportAccepted.set(ack.reader().readVarInt())
            teleportSeen.countDown()
            TimeUnit.MILLISECONDS.sleep(100)
        }
    }

    private fun handleRespawnAndTeleport(
        socket: Socket,
        version: MinecraftVersion,
        chunkBeforePosition: Boolean,
        packetIds: AtomicReference<List<Int>>,
        packetsSeen: CountDownLatch,
    ) {
        socket.use {
            val transport = PacketTransport(it.getInputStream(), it.getOutputStream())
            completeConfiguration(transport, "RespawnBot", version)
            val play = ProtocolRegistry.forVersion(version).play
            fun sendChunk(chunkX: Int, chunkZ: Int) {
                transport.writeFrame(play.levelChunkClientbound) {
                    writeInt(chunkX)
                    writeInt(chunkZ)
                }
            }
            // The bot only reads the dimension type id and dimension key; the rest of the spawn info is ignored.
            transport.writeFrame(play.respawnClientbound) {
                writeVarInt(1)
                writeString("minecraft:the_nether")
            }
            // Block (20.5, -0.5) lies in chunk (1, -1).
            if (chunkBeforePosition) {
                sendChunk(1, -1)
            }
            transport.writeFrame(play.playerPositionClientbound) {
                writeVarInt(TELEPORT_ID)
                writeDouble(20.5)
                writeDouble(64.0)
                writeDouble(-0.5)
                repeat(3) { writeDouble(0.0) }
                writeFloat(0f)
                writeFloat(0f)
                writeVarInt(0)
            }
            val received = MutableList(2) { transport.readFrame().id }
            if (!chunkBeforePosition) {
                sendChunk(0, 0)
                transport.writeFrame(play.keepAliveClientbound) { writeLong(1L) }
                received += transport.readFrame().id
                sendChunk(1, -1)
            }
            received += transport.readFrame().id
            packetIds.set(received)
            packetsSeen.countDown()
            TimeUnit.MILLISECONDS.sleep(100)
        }
    }

    private fun handleTeleportAndInteract(
        socket: Socket,
        version: MinecraftVersion,
        readAcknowledgement: (reader: PacketReader, frameSize: Int) -> Unit,
        interaction: AtomicReference<List<Any>>,
        teleportSeen: CountDownLatch,
        interactionSeen: CountDownLatch,
    ) {
        socket.use {
            val transport = PacketTransport(it.getInputStream(), it.getOutputStream())
            completeConfiguration(transport, "ModernBot", version)
            val play = ProtocolRegistry.forVersion(version).play
            transport.writeFrame(play.playerPositionClientbound) {
                writeVarInt(TELEPORT_ID)
                writeDouble(10.0)
                writeDouble(64.0)
                writeDouble(-5.0)
                writeDouble(0.0)
                writeDouble(0.0)
                writeDouble(0.0)
                writeFloat(180f)
                writeFloat(15f)
                writeVarInt(0)
            }
            val ack = transport.readFrame()
            assertEquals(play.acceptTeleportationServerbound, ack.id)
            val ackReader = ack.reader()
            assertEquals(TELEPORT_ID, ackReader.readVarInt())
            readAcknowledgement(ackReader, ack.data.size)
            teleportSeen.countDown()
            val interact = generateSequence { transport.readFrame() }
                .first { frame -> frame.id == play.interactServerbound }
            val reader = interact.reader()
            interaction.set(listOf(reader.readVarInt(), reader.readVarInt(), reader.readByte(), reader.readBoolean()))
            interactionSeen.countDown()
        }
    }

    private fun handleLoginSuccessAndActions(
        socket: Socket,
        packetIds: AtomicReference<List<Int>>,
        chatMessage: AtomicReference<String>,
        movements: AtomicReference<List<BotLocation>>,
        rotations: AtomicReference<List<BotLocation>>,
        blockActions: AtomicReference<List<BlockAction>>,
        packetsSeen: CountDownLatch,
    ) {
        socket.use {
            val transport = PacketTransport(it.getInputStream(), it.getOutputStream())
            completeConfiguration(transport, "ActionBot")
            val play = ProtocolRegistry.forVersion(MinecraftVersion.V1_21_11).play
            val frames = List(ACTION_PACKET_COUNT) { transport.readFrame() }
            chatMessage.set(PacketReader(frames.first().data).readString())
            packetIds.set(frames.map { frame -> frame.id })
            movements.set(
                frames
                    .filter { frame -> frame.id == play.playerPositionServerbound }
                    .map(::readMovement),
            )
            val rotation = readRotation(frames.first { frame -> frame.id == play.playerRotationServerbound })
            val useItem = PacketReader(frames.first { frame -> frame.id == play.useItemServerbound }.data)
            useItem.readVarInt()
            useItem.readVarInt()
            rotations.set(listOf(rotation, BotLocation(yaw = useItem.readFloat(), pitch = useItem.readFloat())))
            blockActions.set(
                frames
                    .filter { frame -> frame.id == play.playerActionServerbound }
                    .map(::readBlockAction),
            )
            packetsSeen.countDown()
        }
    }

    private fun handleLoginSuccessAndChest(
        socket: Socket,
        clicks: AtomicReference<List<ContainerClick>>,
        clicksSeen: CountDownLatch,
    ) {
        socket.use {
            val transport = PacketTransport(it.getInputStream(), it.getOutputStream())
            completeConfiguration(transport, "ChestBot")
            val play = ProtocolRegistry.forVersion(MinecraftVersion.V1_21_11).play
            assertEquals(play.useItemOnServerbound, transport.readFrame().id)
            transport.writeFrame(play.openScreenClientbound) {
                writeVarInt(CHEST_CONTAINER_ID)
                writeVarInt(SINGLE_CHEST_MENU_TYPE)
            }
            transport.writeFrame(play.containerSetContentClientbound) {
                writeVarInt(CHEST_CONTAINER_ID)
                writeVarInt(CHEST_CONTAINER_STATE_ID)
            }
            clicks.set(
                List(CHEST_CLICK_PACKET_COUNT) {
                    readContainerClick(transport.readFrame(), play.containerClickServerbound)
                },
            )
            clicksSeen.countDown()
        }
    }

    private fun handleLoginSuccessAndSuggestions(socket: Socket, requests: AtomicReference<List<String>>) {
        socket.use {
            val transport = PacketTransport(it.getInputStream(), it.getOutputStream())
            completeConfiguration(transport, "TabBot", MinecraftVersion.V26_3)
            val play = ProtocolRegistry.forVersion(MinecraftVersion.V26_3).play
            val first = transport.readFrame()
            assertEquals(play.commandSuggestionServerbound, first.id)
            val firstReader = first.reader()
            val transactionId = firstReader.readVarInt()
            val firstText = firstReader.readString()
            // A response for another transaction must not complete this request.
            transport.writeFrame(play.commandSuggestionsClientbound) {
                writeVarInt(transactionId + 100)
                writeVarInt(0)
                writeVarInt(0)
                writeVarInt(0)
            }
            transport.writeFrame(play.commandSuggestionsClientbound) {
                writeVarInt(transactionId)
                writeVarInt(firstText.length)
                writeVarInt(0)
                writeVarInt(2)
                writeString("create")
                writeBoolean(true)
                writeBytes(compoundTextComponent("Create a route"))
                writeString("remove")
                writeBoolean(false)
            }
            val second = transport.readFrame()
            assertEquals(play.commandSuggestionServerbound, second.id)
            requests.set(listOf(firstText, second.reader().apply { readVarInt() }.readString()))
            TimeUnit.MILLISECONDS.sleep(300)
        }
    }

    private fun completeConfiguration(
        transport: PacketTransport,
        profileName: String,
        version: MinecraftVersion = MinecraftVersion.V1_21_11,
        onClientInformation: (PacketReader) -> Unit = {},
    ) {
        readLoginStart(transport)
        transport.writeFrame(LoginPackets.LOGIN_SUCCESS_CLIENTBOUND) {
            writeUuid(UUID.randomUUID())
            writeString(profileName)
            writeVarInt(0)
        }
        assertEquals(LoginPackets.LOGIN_ACKNOWLEDGED_SERVERBOUND, transport.readFrame().id)
        val clientInformation = transport.readFrame()
        assertEquals(ConfigurationPackets.CLIENT_INFORMATION_SERVERBOUND, clientInformation.id)
        onClientInformation(clientInformation.reader())
        transport.writeFrame(ConfigurationPackets.FINISH_CONFIGURATION_CLIENTBOUND)
        assertEquals(ConfigurationPackets.FINISH_CONFIGURATION_SERVERBOUND, transport.readFrame().id)
        writePlayLogin(transport, version)
        assertPlayerLoaded(transport, version)
    }

    private fun readLoginStart(transport: PacketTransport) {
        val handshake = transport.readFrame()
        assertEquals(StatusPackets.HANDSHAKE_SERVERBOUND, handshake.id)
        val reader = handshake.reader()
        reader.readVarInt()
        reader.readString()
        reader.readShort()
        assertEquals(NEXT_STATE_LOGIN, reader.readVarInt())
        val login = transport.readFrame()
        assertEquals(LoginPackets.LOGIN_START_SERVERBOUND, login.id)
        val loginReader = login.reader()
        assertNotNull(loginReader.readString())
        assertNotNull(loginReader.readUuid())
    }

    private fun expectedActionPacketIds(): List<Int> {
        val play = ProtocolRegistry.forVersion(MinecraftVersion.V1_21_11).play
        return listOf(
            play.chatMessageServerbound,
            play.playerInputServerbound,
            play.clientTickEndServerbound,
            play.playerPositionServerbound,
            play.clientTickEndServerbound,
            play.playerInputServerbound,
            play.clientTickEndServerbound,
            play.playerInputServerbound,
            play.clientTickEndServerbound,
            play.playerPositionServerbound,
            play.clientTickEndServerbound,
            play.playerInputServerbound,
            play.clientTickEndServerbound,
            play.playerInputServerbound,
            play.clientTickEndServerbound,
            play.playerPositionServerbound,
            play.clientTickEndServerbound,
            play.playerInputServerbound,
            play.clientTickEndServerbound,
            play.playerInputServerbound,
            play.clientTickEndServerbound,
            play.playerPositionServerbound,
            play.clientTickEndServerbound,
            play.playerInputServerbound,
            play.clientTickEndServerbound,
            play.playerInputServerbound,
            play.clientTickEndServerbound,
            play.playerPositionServerbound,
            play.clientTickEndServerbound,
            play.playerInputServerbound,
            play.clientTickEndServerbound,
            play.playerPositionServerbound,
            play.clientTickEndServerbound,
            play.playerInputServerbound,
            play.clientTickEndServerbound,
            play.playerInputServerbound,
            play.clientTickEndServerbound,
            play.playerRotationServerbound,
            play.clientTickEndServerbound,
            play.setHeldItemServerbound,
            play.useItemServerbound,
            play.useItemOnServerbound,
            play.useItemOnServerbound,
            play.playerActionServerbound,
            play.playerActionServerbound,
            play.interactServerbound,
        )
    }
    private fun readMovement(frame: lol.simeon.testify.protocol.transport.PacketFrame): BotLocation {
        val reader = frame.reader()
        return BotLocation(
            x = reader.readDouble(),
            y = reader.readDouble(),
            z = reader.readDouble(),
            onGround = reader.readByte() and ON_GROUND_FLAG == ON_GROUND_FLAG,
        )
    }

    private fun readRotation(frame: lol.simeon.testify.protocol.transport.PacketFrame): BotLocation {
        val reader = frame.reader()
        return BotLocation(
            yaw = reader.readFloat(),
            pitch = reader.readFloat(),
            onGround = reader.readByte() and ON_GROUND_FLAG == ON_GROUND_FLAG,
        )
    }

    private fun readContainerClick(
        frame: lol.simeon.testify.protocol.transport.PacketFrame,
        expectedPacketId: Int,
    ): ContainerClick {
        assertEquals(expectedPacketId, frame.id)
        val reader = frame.reader()
        val click = ContainerClick(
            containerId = reader.readVarInt(),
            stateId = reader.readVarInt(),
            slot = reader.readShort(),
            button = reader.readByte(),
            clickType = reader.readVarInt(),
        )
        assertEquals(0, reader.readVarInt())
        assertEquals(false, reader.readBoolean())
        return click
    }

    private fun readBlockAction(frame: lol.simeon.testify.protocol.transport.PacketFrame): BlockAction {
        val reader = frame.reader()
        return BlockAction(
            action = reader.readVarInt(),
            position = readPosition(reader.readLong()),
            face = BlockFace.entries[reader.readByte()],
        )
    }

    private fun readPosition(packed: Long): BlockPosition {
        val x = packed shr POSITION_X_SHIFT
        val y = packed shl POSITION_Y_LEFT_SHIFT shr POSITION_Y_RIGHT_SHIFT
        val z = packed shl POSITION_Z_LEFT_SHIFT shr POSITION_Z_RIGHT_SHIFT
        return BlockPosition(x.toInt(), y.toInt(), z.toInt())
    }

    private fun assertMovementSequence(actual: List<BotLocation>) {
        assertEquals(6, actual.size)
        assertLocation(actual[0], x = 0.0, y = 0.0, z = 0.43)
        assertLocation(actual[1], x = 0.0, y = 0.0, z = 0.215)
        assertLocation(actual[2], x = -0.215, y = 0.0, z = 0.215)
        assertLocation(actual[3], x = 0.43, y = 0.0, z = 0.215)
        assertLocation(actual[4], x = 0.43, y = 0.42, z = 0.215, onGround = false)
        assertLocation(actual[5], x = 0.43, y = 0.0, z = 0.215)
    }

    private fun assertLocation(
        actual: BotLocation,
        x: Double,
        y: Double,
        z: Double,
        onGround: Boolean = true,
    ) {
        assertEquals(x, actual.x, MOVEMENT_TOLERANCE)
        assertEquals(y, actual.y, MOVEMENT_TOLERANCE)
        assertEquals(z, actual.z, MOVEMENT_TOLERANCE)
        assertEquals(onGround, actual.onGround)
    }

    private fun waitUntilTranscriptContains(
        bot: lol.simeon.testify.client.bot.MinecraftBot,
        fragment: String,
    ): Boolean =
        waitUntilTranscriptContains(bot, BotEventType.CHAT_RECEIVED, fragment)

    private fun waitUntilTranscriptContains(
        bot: lol.simeon.testify.client.bot.MinecraftBot,
        type: BotEventType,
        fragment: String,
    ): Boolean {
        val deadline = System.nanoTime() + Duration.ofSeconds(5).toNanos()
        while (System.nanoTime() < deadline) {
            if (bot.transcript.containsMessage(type, fragment)) {
                return true
            }
            TimeUnit.MILLISECONDS.sleep(10)
        }
        return false
    }

    private fun writeKnownPackSelection(writer: lol.simeon.testify.protocol.codec.PacketWriter) {
        writer.writeVarInt(1)
        writer.writeString("minecraft")
        writer.writeString("core")
        writer.writeString("1.21.11")
    }

    private fun assertKnownPackSelection(frame: lol.simeon.testify.protocol.transport.PacketFrame) {
        val reader = frame.reader()
        assertEquals(1, reader.readVarInt())
        assertEquals("minecraft", reader.readString())
        assertEquals("core", reader.readString())
        assertEquals("1.21.11", reader.readString())
    }

    private fun assertPlayerLoaded(transport: PacketTransport, version: MinecraftVersion = MinecraftVersion.V1_21_11) {
        val play = ProtocolRegistry.forVersion(version).play
        assertEquals(play.playerLoadedServerbound, transport.readFrame().id)
    }

    private fun writePlayLogin(transport: PacketTransport, version: MinecraftVersion = MinecraftVersion.V1_21_11) {
        val play = ProtocolRegistry.forVersion(version).play
        transport.writeFrame(play.loginClientbound) {
            writeInt(FAKE_PLAYER_ENTITY_ID)
        }
    }

    private fun binaryStringComponent(text: String): ByteArray {
        val payload = text.toByteArray(StandardCharsets.UTF_8)
        require(payload.size <= UShort.MAX_VALUE.toInt()) { "Binary test component is too large." }
        return byteArrayOf(
            TAG_STRING,
            (payload.size ushr BYTE_BITS).toByte(),
            payload.size.toByte(),
        ) + payload
    }

    private fun compoundTextComponent(text: String): ByteArray {
        val key = "text".toByteArray(StandardCharsets.UTF_8)
        val value = text.toByteArray(StandardCharsets.UTF_8)
        return byteArrayOf(TAG_COMPOUND, TAG_STRING, 0, key.size.toByte()) + key +
            byteArrayOf(0, value.size.toByte()) + value + byteArrayOf(TAG_END)
    }

    private companion object {
        private const val FAKE_PLAYER_ENTITY_ID = 1234
        private const val ACTION_PACKET_COUNT = 46
        private const val BYTE_BITS = 8
        private const val CHEST_CLICK_PACKET_COUNT = 4
        private const val CHEST_CONTAINER_ID = 3
        private const val CHEST_CONTAINER_STATE_ID = 7
        private const val CONTAINER_CLICK_PICKUP = 0
        private const val LEFT_MOUSE_BUTTON = 0
        private const val SINGLE_CHEST_MENU_TYPE = 10
        private const val CONFIGURATION_KEEP_ALIVE_ID = 42L
        private const val ON_GROUND_FLAG = 0x01
        private const val POSITION_X_SHIFT = 38
        private const val POSITION_Y_LEFT_SHIFT = 52
        private const val POSITION_Y_RIGHT_SHIFT = 52
        private const val POSITION_Z_LEFT_SHIFT = 26
        private const val POSITION_Z_RIGHT_SHIFT = 38
        private const val START_DESTROY_BLOCK = 0
        private const val STOP_DESTROY_BLOCK = 2
        private const val TAG_END: Byte = 0
        private const val TAG_STRING: Byte = 8
        private const val TAG_COMPOUND: Byte = 10
        private const val TELEPORT_ID = 37
        private const val MOVEMENT_TOLERANCE = 0.000_001
    }
}

private data class BlockAction(
    val action: Int,
    val position: BlockPosition,
    val face: BlockFace,
)

private data class ContainerClick(
    val containerId: Int,
    val stateId: Int,
    val slot: Int,
    val button: Int,
    val clickType: Int,
)
