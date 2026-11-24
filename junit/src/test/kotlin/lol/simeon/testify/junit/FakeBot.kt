package lol.simeon.testify.junit

import java.time.Duration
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

class FakeBot(
    override val profile: BotProfile = BotProfile("FakeBot"),
) : BotController {
    override val address: ServerAddress = ServerAddress("127.0.0.1")
    override val version: MinecraftVersion = MinecraftVersion.V1_21_11
    override val connectedPlayers: List<PlayerInfo> = emptyList()
    override val location: BotLocation = BotLocation()
    override val selectedHotbarSlot: Int = 0
    override val transcript: BotTranscript = BotTranscript()
    override var lastDisconnectReason: DisconnectReason? = null
    var suggestions: List<String> = emptyList()
    override var isConnected: Boolean = false
        private set

    override fun connect() {
        isConnected = true
        transcript.record(BotEventType.CONNECTED, "Connected")
    }

    override fun disconnect(reason: String) {
        isConnected = false
        lastDisconnectReason = DisconnectReason(reason)
    }

    override fun awaitDisconnect(timeout: Duration): DisconnectReason? = lastDisconnectReason
    override fun awaitConnected(timeout: Duration): Boolean = isConnected
    override fun chat(message: String) = Unit
    override fun command(command: String) = Unit
    override fun tabComplete(text: String, timeout: Duration): List<String> = suggestions
    override fun walkForward(ticks: Int) = Unit
    override fun walkBackward(ticks: Int) = Unit
    override fun strafeLeft(ticks: Int) = Unit
    override fun strafeRight(ticks: Int) = Unit
    override fun jump() = Unit
    override fun setSneaking(enabled: Boolean) = Unit
    override fun look(yaw: Float, pitch: Float) = Unit
    override fun selectHotbarSlot(slot: Int) = Unit
    override fun useHeldItem(hand: Hand) = Unit
    override fun swing(hand: Hand) = Unit
    override fun interactBlock(position: BlockPosition, face: BlockFace, hand: Hand) = Unit
    override fun openChest(position: BlockPosition, face: BlockFace, hand: Hand) = Unit
    override fun placeItemInChest(chestSlot: Int, playerInventorySlot: Int) = Unit
    override fun takeItemFromChest(chestSlot: Int, playerInventorySlot: Int) = Unit
    override fun placeBlock(position: BlockPosition, face: BlockFace, hand: Hand) = Unit
    override fun breakBlock(position: BlockPosition, face: BlockFace) = Unit
    override fun interactEntity(entityId: Int, hand: Hand, sneaking: Boolean) = Unit
    override val entityId: Int = 1
    override fun attack(entityId: Int) = Unit
    override fun close() = Unit
}
