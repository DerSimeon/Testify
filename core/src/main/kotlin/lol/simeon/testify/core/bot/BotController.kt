package lol.simeon.testify.core.bot

import java.time.Duration
import lol.simeon.testify.core.model.BlockFace
import lol.simeon.testify.core.model.BlockPosition
import lol.simeon.testify.core.model.BotLocation
import lol.simeon.testify.core.model.BotProfile
import lol.simeon.testify.core.model.DisconnectReason
import lol.simeon.testify.core.model.Hand
import lol.simeon.testify.core.model.MinecraftVersion
import lol.simeon.testify.core.model.PlayerInfo
import lol.simeon.testify.core.model.ServerAddress

/**
 * Common control surface for a protocol bot connected to a Minecraft server.
 *
 * Test code normally obtains bots from `TestifyContext.connectBot(...)` and then uses these
 * methods to send player-like chat, commands, movement, and interaction packets.
 */
@Suppress("TooManyFunctions")
public interface BotController : AutoCloseable {
    /** The offline-mode profile used by this bot. */
    public val profile: BotProfile

    /** Server address the bot targets. */
    public val address: ServerAddress

    /** Protocol version used for this bot connection. */
    public val version: MinecraftVersion

    /** Players observed from status samples or tab-list packets. */
    public val connectedPlayers: List<PlayerInfo>

    /** Last structured disconnect reason observed by the bot, if any. */
    public val lastDisconnectReason: DisconnectReason?

    /** True after the bot has received the play login packet and before it disconnects. */
    public val isConnected: Boolean

    /** Last client-side position and orientation tracked by the bot. */
    public val location: BotLocation

    /** Currently selected hotbar slot, from 0 to 8. */
    public val selectedHotbarSlot: Int

    /** Chronological transcript of commands, chat, movement, and server messages. */
    public val transcript: BotTranscript

    /** Opens the socket and reaches the play login packet using offline/local authentication. */
    public fun connect(): Unit

    /** Closes the connection and records [reason] in the bot transcript. */
    public fun disconnect(reason: String = "Test complete"): Unit

    /** Waits for a server-side disconnect and returns the observed reason, if one arrived. */
    public fun awaitDisconnect(timeout: Duration = Duration.ofSeconds(10)): DisconnectReason?

    /** Waits until the bot has received the play login packet. */
    public fun awaitConnected(timeout: Duration = Duration.ofSeconds(10)): Boolean

    /** Sends a normal player chat message. */
    public fun chat(message: String): Unit

    /** Sends a player command, with or without a leading slash. */
    public fun command(command: String): Unit

    /**
     * Asks the server for command suggestions as if the player pressed Tab after typing [text],
     * the full chat input including the leading `/`, and returns the suggested matches.
     *
     * Suggestions come from the server's command tree for this player, so commands and arguments
     * the player lacks permission for are absent. Paper sends no response when there is nothing
     * to suggest, so an input without matches fails after [timeout] like a lost response.
     *
     * @throws IllegalStateException when no suggestions arrive within [timeout].
     */
    public fun tabComplete(text: String, timeout: Duration = Duration.ofSeconds(5)): List<String>

    /** Moves the bot forward for the requested number of server ticks. */
    public fun walkForward(ticks: Int = 1): Unit

    /** Moves the bot backward for the requested number of server ticks. */
    public fun walkBackward(ticks: Int = 1): Unit

    /** Strafes the bot left for the requested number of server ticks. */
    public fun strafeLeft(ticks: Int = 1): Unit

    /** Strafes the bot right for the requested number of server ticks. */
    public fun strafeRight(ticks: Int = 1): Unit

    /** Emits a simple jump movement sequence. */
    public fun jump(): Unit

    /** Starts or stops sneaking. */
    public fun setSneaking(enabled: Boolean): Unit

    /** Rotates the bot view. */
    public fun look(yaw: Float, pitch: Float): Unit

    /** Selects a hotbar slot from 0 to 8. */
    public fun selectHotbarSlot(slot: Int): Unit

    /** Uses the currently held item. */
    public fun useHeldItem(hand: Hand = Hand.MAIN): Unit

    /**
     * Swings the bot's arm, which makes the server fire `PlayerAnimationEvent`.
     *
     * From 26.3 the protocol only has a main-hand swing, so [Hand.OFF] is rejected there.
     */
    public fun swing(hand: Hand = Hand.MAIN): Unit

    /** Interacts with a block face using the selected hand. */
    public fun interactBlock(position: BlockPosition, face: BlockFace = BlockFace.UP, hand: Hand = Hand.MAIN): Unit

    /** Opens a chest-like block by sending a normal block interaction packet. */
    public fun openChest(position: BlockPosition, face: BlockFace = BlockFace.UP, hand: Hand = Hand.MAIN): Unit

    /**
     * Moves the item stack from [playerInventorySlot] into [chestSlot] in the currently open chest menu.
     *
     * Slot numbers are raw menu slot ids: for a single chest, chest slots are 0..26,
     * player inventory slots are 27..53, and hotbar slots are 54..62.
     */
    public fun placeItemInChest(chestSlot: Int, playerInventorySlot: Int): Unit

    /**
     * Moves the item stack from [chestSlot] into [playerInventorySlot] in the currently open chest menu.
     *
     * Slot numbers are raw menu slot ids: for a single chest, chest slots are 0..26,
     * player inventory slots are 27..53, and hotbar slots are 54..62.
     */
    public fun takeItemFromChest(chestSlot: Int, playerInventorySlot: Int): Unit

    /**
     * Attempts to place the currently held block against [position] on [face].
     *
     * The server applies normal survival/adventure validation, so the bot must be close enough
     * and holding a placeable item for a real block to appear.
     */
    public fun placeBlock(position: BlockPosition, face: BlockFace = BlockFace.UP, hand: Hand = Hand.MAIN): Unit

    /**
     * Attempts to break the block at [position] by sending start and finish destroy actions.
     *
     * The server applies normal game-mode, tool, reach, and protection checks.
     */
    public fun breakBlock(position: BlockPosition, face: BlockFace = BlockFace.UP): Unit

    /** Interacts with an entity id using the selected hand. */
    public fun interactEntity(entityId: Int, hand: Hand = Hand.MAIN, sneaking: Boolean = false): Unit

    /**
     * Entity id the server assigned to this bot's player, read from the play login packet.
     *
     * @throws IllegalStateException before the bot has received the play login packet.
     */
    public val entityId: Int

    /**
     * Attacks (left-clicks) the entity with [entityId] with the held item, then swings the main hand
     * like the vanilla client does.
     *
     * The server applies normal reach, PvP, game-mode, and invulnerability checks, so the target must
     * be within attack range and damageable for `EntityDamageByEntityEvent` to fire.
     */
    public fun attack(entityId: Int): Unit

    /** Attacks another bot's player; see [attack]. */
    public fun attack(target: BotController): Unit = attack(target.entityId)
}
