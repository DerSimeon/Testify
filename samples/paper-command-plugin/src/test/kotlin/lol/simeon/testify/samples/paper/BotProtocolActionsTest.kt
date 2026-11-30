package lol.simeon.testify.samples.paper

import java.time.Duration
import lol.simeon.testify.core.bot.BotController
import lol.simeon.testify.core.bot.BotEventType
import lol.simeon.testify.core.model.BlockFace
import lol.simeon.testify.core.model.BlockPosition
import lol.simeon.testify.core.model.Hand
import lol.simeon.testify.core.model.MinecraftVersion
import lol.simeon.testify.helper.api.LocationSnapshot
import lol.simeon.testify.junit.ResetAction
import lol.simeon.testify.junit.TestifyContext
import lol.simeon.testify.junit.TestifyServer
import lol.simeon.testify.junit.shouldReceiveChatContaining
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.condition.EnabledIf

@TestifyServer(
    // Accepts https://aka.ms/MinecraftEULA for the managed test server.
    acceptEula = true,
    plugins = ["build/libs/paper-command-plugin.jar"],
    helperPlugin = true,
    resetActions = [ResetAction.DELETE_WORLD],
    // Random terrain buried test blocks, blocked chests, and dropped gravel onto placed blocks.
    serverProperties = ["level-type=minecraft:flat"],
)
@EnabledIf("realTestsEnabled")
class BotProtocolActionsTest {
    @Test
    fun `bot lifecycle chat and command packets are visible to the server`(context: TestifyContext) {
        val bot = context.bot("LifeBot")

        assertFalse(bot.awaitConnected(Duration.ofMillis(100)))
        bot.connect()
        assertTrue(bot.awaitConnected(Duration.ofSeconds(5)))
        assertServerEvent(context, "connect-join", "join", bot.profile.name, contains = "joined")
        assertThrows(IllegalStateException::class.java) { bot.connect() }

        bot.chat("testify-chat-packet")
        assertServerEvent(context, "chat-happy", "chat", bot.profile.name, contains = "testify-chat-packet")

        context.helper.grantPermission(bot.profile.name, RewardPlugin.REWARD_PERMISSION)
        bot.command("reward")
        assertServerEvent(context, "command-happy", "command", bot.profile.name, contains = "reward")
        bot.shouldReceiveChatContaining("Reward granted")
        context.assertions.playerInventoryContains(bot.profile.name, "DIAMOND")

        bot.disconnect("dogfood done")
        assertEquals("dogfood done", bot.awaitDisconnect(Duration.ofSeconds(5))?.message)
        assertServerEvent(context, "disconnect-quit", "quit", bot.profile.name, contains = "quit")
    }

    @Test
    fun `bot command unhappy path is visible to the server`(context: TestifyContext) {
        val bot = context.connectBot("DeniedBot")
        context.helper.revokePermission(bot.profile.name, RewardPlugin.REWARD_PERMISSION)

        bot.command("reward")

        assertServerEvent(context, "command-denied", "command", bot.profile.name, contains = "reward")
        bot.shouldReceiveChatContaining("do not have permission")
        context.assertions.playerInventoryDoesNotContain(bot.profile.name, "DIAMOND")
    }

    @Test
    fun `bot movement look jump and sneaking packets are visible to the server`(context: TestifyContext) {
        val bot = context.connectBot("MoveBot")
        context.helper.dispatchConsoleCommand("gamemode creative ${bot.profile.name}")
        context.helper.dispatchConsoleCommand("fill 21 79 19 24 79 22 minecraft:stone")
        waitForTeleportAck(context, bot) {
            context.helper.dispatchConsoleCommand("tp ${bot.profile.name} 22 80 20")
        }
        context.assertions.playerNearLocation(bot.profile.name, LocationSnapshot("world", 22.5, 80.0, 20.5))
        context.helper.dispatchConsoleCommand("sampleclear ${bot.profile.name}")

        bot.look(yaw = 0f, pitch = 15f)
        assertServerCheck(context, "look-happy", "samplecheck pose look-happy ${bot.profile.name} 0 15 0.1")

        bot.walkForward(ticks = 2)
        assertServerEvent(context, "walk-forward", "input", bot.profile.name, contains = "forward")

        bot.walkBackward(ticks = 2)
        assertServerEvent(context, "walk-backward", "input", bot.profile.name, contains = "backward")

        bot.strafeRight(ticks = 2)
        assertServerEvent(context, "strafe-right", "input", bot.profile.name, contains = "right")

        bot.strafeLeft(ticks = 2)
        assertServerEvent(context, "strafe-left", "input", bot.profile.name, contains = "left")

        bot.jump()
        assertServerEvent(context, "jump-happy", "input", bot.profile.name, contains = "jump")

        context.helper.dispatchConsoleCommand("sampleclear ${bot.profile.name}")
        bot.setSneaking(true)
        assertServerEvent(context, "sneak-start", "input", bot.profile.name, contains = "sneak")

        // Third input event is the post-walk release, which used to clear sneaking.
        bot.walkForward(ticks = 2)
        assertServerEvent(context, "sneak-walk", "input", bot.profile.name, minCount = 3, contains = "forward,sneak")
        assertServerCheck(context, "sneak-kept", "samplecheck sneaking sneak-kept ${bot.profile.name} true")

        bot.setSneaking(false)
        assertServerEvent(context, "sneak-stop", "input", bot.profile.name, contains = "none")
        assertServerCheck(context, "sneak-cleared", "samplecheck sneaking sneak-cleared ${bot.profile.name} false")
    }

    @Test
    fun `bot movement is accepted right after a cross-world teleport`(context: TestifyContext) {
        val bot = context.connectBot("NetherBot")
        context.helper.dispatchConsoleCommand("gamemode creative ${bot.profile.name}")
        waitForTeleportAck(context, bot) {
            // Above the nether roof, so the spot is air whatever the terrain.
            context.helper.dispatchConsoleCommand("execute in minecraft:the_nether run tp ${bot.profile.name} 0.5 130 0.5")
        }
        context.await.until("${bot.profile.name} to announce player loaded", Duration.ofSeconds(10)) {
            bot.transcript.containsMessage(BotEventType.ACTION_SENT, "player_loaded")
        }
        val arrived = context.helper.player(bot.profile.name)?.location
        assertTrue(arrived?.world.orEmpty().contains("nether"), "Expected the nether but was $arrived")

        // Paper drops movement until the client reports loaded or 60 ticks pass, so move right away.
        bot.look(yaw = 0f, pitch = 0f)
        bot.walkForward(ticks = 2)

        context.assertions.playerNearLocation(bot.profile.name, checkNotNull(arrived).copy(z = 0.93), tolerance = 0.1)
    }

    @Test
    fun `bot held slot and item use packets have server-visible happy and unhappy paths`(context: TestifyContext) {
        val happy = context.connectBot("ItemBot")
        context.helper.dispatchConsoleCommand("gamemode creative ${happy.profile.name}")
        context.helper.dispatchConsoleCommand("clear ${happy.profile.name}")
        context.helper.dispatchConsoleCommand("item replace entity ${happy.profile.name} hotbar.2 with minecraft:snowball 1")
        context.assertions.playerInventoryContains(happy.profile.name, "SNOWBALL")

        happy.selectHotbarSlot(2)
        assertServerEvent(context, "slot-happy", "held-slot", happy.profile.name, contains = "2")
        assertServerCheck(context, "held-happy", "samplecheck held held-happy ${happy.profile.name} 2")

        // Paper reports use-item as a block click when the view ray hits a block, so look at the sky.
        happy.look(yaw = 0f, pitch = -90f)
        happy.useHeldItem()
        assertServerEvent(context, "use-item-happy", "use-item", happy.profile.name, contains = "SNOWBALL")

        val empty = context.connectBot("EmptyUseBot")
        context.helper.dispatchConsoleCommand("gamemode creative ${empty.profile.name}")
        context.helper.dispatchConsoleCommand("clear ${empty.profile.name}")

        empty.selectHotbarSlot(0)
        assertServerNoEvent(context, "slot-no-change", "held-slot", empty.profile.name)

        empty.useHeldItem()
        assertServerNoEvent(context, "use-item-empty", "use-item", empty.profile.name)
    }

    @Test
    fun `bot arm swing packets are visible to the server`(context: TestifyContext) {
        val bot = context.connectBot("SwingBot")
        context.helper.dispatchConsoleCommand("gamemode creative ${bot.profile.name}")
        // On 26.3 the swing ray-traces like a left click, so look at the sky.
        bot.look(yaw = 0f, pitch = -90f)

        bot.swing()
        assertServerEvent(context, "swing-main", "swing", bot.profile.name, contains = "ARM_SWING:HAND")

        if (bot.version < MinecraftVersion.V26_3) {
            bot.swing(Hand.OFF)
            assertServerEvent(context, "swing-off", "swing", bot.profile.name, contains = "ARM_SWING:OFF_HAND")
        } else {
            assertThrows(IllegalArgumentException::class.java) { bot.swing(Hand.OFF) }
        }
    }

    @Test
    fun `bot block interaction placement and breaking packets are visible to the server`(context: TestifyContext) {
        val bot = context.connectBot("BlockBot")
        val interactTarget = BlockPosition(10, 80, 9)
        val placeTarget = BlockPosition(10, 80, 10)
        val placed = BlockPosition(10, 81, 10)

        context.helper.dispatchConsoleCommand("gamemode creative ${bot.profile.name}")
        context.helper.dispatchConsoleCommand("clear ${bot.profile.name}")
        context.helper.dispatchConsoleCommand("give ${bot.profile.name} minecraft:stone 1")
        waitForTeleportAck(context, bot) {
            context.helper.dispatchConsoleCommand("tp ${bot.profile.name} 10 80 12")
        }
        context.assertions.playerNearLocation(bot.profile.name, LocationSnapshot("world", 10.5, 80.0, 12.5))
        setBlock(context, interactTarget, "minecraft:note_block")
        setBlock(context, placeTarget, "minecraft:stone")
        setBlock(context, placed, "minecraft:air")
        context.assertions.playerInventoryContains(bot.profile.name, "STONE")

        bot.selectHotbarSlot(1)
        assertServerCheck(context, "block-held-empty", "samplecheck held block-held-empty ${bot.profile.name} 1")
        bot.interactBlock(interactTarget, BlockFace.SOUTH)
        assertServerEvent(context, "interact-block-happy", "interact-block", bot.profile.name, contains = "10,80,9")

        bot.selectHotbarSlot(0)
        assertServerCheck(context, "block-held-stone", "samplecheck held block-held-stone ${bot.profile.name} 0")
        bot.placeBlock(placeTarget, BlockFace.UP)
        assertServerCheck(context, "block-place", "samplecheck block block-place ${placed.x} ${placed.y} ${placed.z} STONE")
        assertServerEvent(context, "block-place-event", "block-place", bot.profile.name, contains = "10,81,10")

        bot.breakBlock(placed, BlockFace.UP)
        assertServerCheck(context, "block-break", "samplecheck block block-break ${placed.x} ${placed.y} ${placed.z} AIR")
        assertServerEvent(context, "block-break-event", "block-break", bot.profile.name, contains = "10,81,10")
    }

    @Test
    fun `bot block actions have server-visible unhappy paths`(context: TestifyContext) {
        val bot = context.connectBot("NoBlockBot")
        val target = BlockPosition(14, 80, 10)
        val placed = BlockPosition(14, 81, 10)
        val far = BlockPosition(80, 80, 80)

        context.helper.dispatchConsoleCommand("gamemode creative ${bot.profile.name}")
        context.helper.dispatchConsoleCommand("clear ${bot.profile.name}")
        waitForTeleportAck(context, bot) {
            context.helper.dispatchConsoleCommand("tp ${bot.profile.name} 14 80 12")
        }
        context.assertions.playerNearLocation(bot.profile.name, LocationSnapshot("world", 14.5, 80.0, 12.5))
        setBlock(context, target, "minecraft:stone")
        setBlock(context, placed, "minecraft:air")
        context.helper.dispatchConsoleCommand("gamemode survival ${bot.profile.name}")

        bot.selectHotbarSlot(0)
        bot.placeBlock(target, BlockFace.UP)
        assertServerCheck(context, "place-empty-hand", "samplecheck block place-empty-hand ${placed.x} ${placed.y} ${placed.z} AIR")
        assertServerNoEvent(context, "place-empty-event", "block-place", bot.profile.name)

        context.helper.dispatchConsoleCommand("sampleclear ${bot.profile.name}")
        bot.interactBlock(far, BlockFace.UP)
        assertServerNoEvent(context, "interact-far", "interact-block", bot.profile.name)

        context.helper.dispatchConsoleCommand("gamemode adventure ${bot.profile.name}")
        bot.breakBlock(target, BlockFace.UP)
        assertServerCheck(context, "break-adventure", "samplecheck block break-adventure ${target.x} ${target.y} ${target.z} STONE")
        assertServerNoEvent(context, "break-adventure-event", "block-break", bot.profile.name)
    }

    @Test
    fun `bot chest packets are visible to the server`(context: TestifyContext) {
        val bot = context.connectBot("ChestBot")
        val chest = BlockPosition(12, 80, 10)

        context.helper.dispatchConsoleCommand("gamemode creative ${bot.profile.name}")
        context.helper.dispatchConsoleCommand("clear ${bot.profile.name}")
        context.helper.dispatchConsoleCommand("give ${bot.profile.name} minecraft:diamond 1")
        waitForTeleportAck(context, bot) {
            context.helper.dispatchConsoleCommand("tp ${bot.profile.name} 12 80 12")
        }
        context.assertions.playerNearLocation(bot.profile.name, LocationSnapshot("world", 12.5, 80.0, 12.5))
        // A solid block above a chest stops it from opening.
        setBlock(context, BlockPosition(chest.x, chest.y + 1, chest.z), "minecraft:air")
        setBlock(context, chest, "minecraft:chest")
        context.helper.dispatchConsoleCommand("data merge block ${chest.x} ${chest.y} ${chest.z} {Items:[]}")
        context.assertions.playerInventoryContains(bot.profile.name, "DIAMOND")

        bot.selectHotbarSlot(1)
        bot.openChest(chest)
        assertServerEvent(context, "open-chest-happy", "interact-block", bot.profile.name, contains = "12,80,10")

        bot.placeItemInChest(chestSlot = 0, playerInventorySlot = 54)
        assertServerCheck(context, "chest-place", "samplecheck chest chest-place ${chest.x} ${chest.y} ${chest.z} 0 DIAMOND 1")

        bot.takeItemFromChest(chestSlot = 0, playerInventorySlot = 54)
        assertServerCheck(context, "chest-take", "samplecheck chest chest-take ${chest.x} ${chest.y} ${chest.z} 0 AIR 0")
        context.assertions.playerInventoryContains(bot.profile.name, "DIAMOND")
    }

    @Test
    fun `bot chest packets have server-visible unhappy paths`(context: TestifyContext) {
        val bot = context.connectBot("EmptyChestBot")
        val chest = BlockPosition(16, 80, 10)
        val air = BlockPosition(16, 80, 12)

        context.helper.dispatchConsoleCommand("gamemode creative ${bot.profile.name}")
        context.helper.dispatchConsoleCommand("clear ${bot.profile.name}")
        waitForTeleportAck(context, bot) {
            context.helper.dispatchConsoleCommand("tp ${bot.profile.name} 16 80 12")
        }
        context.assertions.playerNearLocation(bot.profile.name, LocationSnapshot("world", 16.5, 80.0, 12.5))
        // A solid block above a chest stops it from opening.
        setBlock(context, BlockPosition(chest.x, chest.y + 1, chest.z), "minecraft:air")
        setBlock(context, chest, "minecraft:chest")
        context.helper.dispatchConsoleCommand("data merge block ${chest.x} ${chest.y} ${chest.z} {Items:[]}")
        setBlock(context, air, "minecraft:air")

        bot.openChest(air)
        assertServerEvent(context, "open-air", "interact-block", bot.profile.name, contains = "AIR")
        assertServerNoEvent(context, "open-air-inventory", "open-inventory", bot.profile.name)

        bot.openChest(chest)
        assertServerEvent(context, "open-empty-chest", "interact-block", bot.profile.name, contains = "16,80,10")

        bot.placeItemInChest(chestSlot = 0, playerInventorySlot = 54)
        assertServerCheck(context, "chest-place-empty", "samplecheck chest chest-place-empty ${chest.x} ${chest.y} ${chest.z} 0 AIR 0")

        bot.takeItemFromChest(chestSlot = 0, playerInventorySlot = 54)
        assertServerCheck(context, "chest-take-empty", "samplecheck chest chest-take-empty ${chest.x} ${chest.y} ${chest.z} 0 AIR 0")
        context.assertions.playerInventoryDoesNotContain(bot.profile.name, "DIAMOND")
    }

    @Test
    fun `bot entity interaction packets have server-visible happy and unhappy paths`(context: TestifyContext) {
        val bot = context.connectBot("EntityBot")
        context.helper.dispatchConsoleCommand("gamemode creative ${bot.profile.name}")
        waitForTeleportAck(context, bot) {
            context.helper.dispatchConsoleCommand("tp ${bot.profile.name} 30 80 30")
        }
        context.assertions.playerNearLocation(bot.profile.name, LocationSnapshot("world", 30.5, 80.0, 30.5))
        val entityId = spawnEntity(context, "entity-target", x = 30.5, y = 80.0, z = 32.0)

        bot.interactEntity(entityId)
        assertServerEvent(context, "entity-interact-happy", "interact-entity", bot.profile.name, contains = entityId.toString())

        val invalid = context.connectBot("BadEntityBot")
        context.helper.dispatchConsoleCommand("gamemode creative ${invalid.profile.name}")
        waitForTeleportAck(context, invalid) {
            context.helper.dispatchConsoleCommand("tp ${invalid.profile.name} 32 80 30")
        }
        invalid.interactEntity(999999)
        assertServerNoEvent(context, "entity-interact-missing", "interact-entity", invalid.profile.name)
    }

    @Test
    fun `bot attacks on bots and entities and the client locale are visible to the server`(context: TestifyContext) {
        val attacker = context.connectBot("AttackBot", locale = "de_de")
        assertServerEvent(context, "locale-join", "join", attacker.profile.name, contains = "de_DE")
        val victim = context.connectBot("VictimBot")
        waitForTeleportAck(context, attacker) {
            context.helper.dispatchConsoleCommand("tp ${attacker.profile.name} 40 80 40")
        }
        waitForTeleportAck(context, victim) {
            context.helper.dispatchConsoleCommand("tp ${victim.profile.name} 41 80 40")
        }

        attacker.attack(victim)
        assertServerEvent(context, "attack-bot", "attack", attacker.profile.name, contains = victim.entityId.toString())

        val entityId = spawnEntity(context, "attack-target", x = 40.5, y = 80.0, z = 41.5)
        attacker.attack(entityId)
        assertServerEvent(context, "attack-entity", "attack", attacker.profile.name, contains = entityId.toString())
    }

    @Test
    fun `bot rejects invalid inputs before sending impossible packets`(context: TestifyContext) {
        val bot = context.connectBot("InvalidBot")

        assertThrows(IllegalArgumentException::class.java) { bot.chat("x".repeat(257)) }
        assertThrows(IllegalArgumentException::class.java) { bot.command(" ") }
        assertThrows(IllegalArgumentException::class.java) { bot.walkForward(0) }
        assertThrows(IllegalArgumentException::class.java) { bot.walkBackward(0) }
        assertThrows(IllegalArgumentException::class.java) { bot.strafeLeft(0) }
        assertThrows(IllegalArgumentException::class.java) { bot.strafeRight(0) }
        assertThrows(IllegalArgumentException::class.java) { bot.selectHotbarSlot(-1) }
        assertThrows(IllegalArgumentException::class.java) { bot.selectHotbarSlot(9) }
        assertThrows(IllegalArgumentException::class.java) { bot.placeItemInChest(chestSlot = -1, playerInventorySlot = 54) }
        assertThrows(IllegalArgumentException::class.java) { bot.takeItemFromChest(chestSlot = 0, playerInventorySlot = -1) }
        assertThrows(IllegalStateException::class.java) { bot.placeItemInChest(chestSlot = 0, playerInventorySlot = 54) }
        assertThrows(IllegalStateException::class.java) { bot.takeItemFromChest(chestSlot = 0, playerInventorySlot = 54) }

        bot.disconnect("invalid input checks done")
    }

    private fun waitForTeleportAck(context: TestifyContext, bot: BotController, action: () -> Unit) {
        context.await.until("${bot.profile.name} initial teleport acknowledgement", Duration.ofSeconds(10)) {
            bot.teleportAckCount() > 0
        }
        val before = bot.teleportAckCount()
        action()
        context.await.until("${bot.profile.name} to acknowledge teleport", Duration.ofSeconds(10)) {
            bot.teleportAckCount() > before
        }
    }

    private fun BotController.teleportAckCount(): Int =
        transcript.events.count { event ->
            event.type == BotEventType.MOVEMENT_SENT && event.message.contains("accept_teleportation")
        }

    private fun assertServerEvent(
        context: TestifyContext,
        label: String,
        kind: String,
        player: String,
        minCount: Int = 1,
        contains: String = "",
    ) {
        val command = listOf("samplecheck", "event", label, kind, player, minCount.toString(), contains)
            .filter { it.isNotBlank() }
            .joinToString(" ")
        assertServerCheck(context, label, command)
    }

    private fun assertServerNoEvent(context: TestifyContext, label: String, kind: String, player: String) {
        Thread.sleep(500)
        assertServerCheck(context, label, "samplecheck noevent $label $kind $player")
    }

    private fun assertServerCheck(context: TestifyContext, label: String, command: String) {
        val marker = "TESTIFY_SAMPLE_CHECK $label PASS"
        context.await.untilAsserted(marker, Duration.ofSeconds(10)) {
            context.helper.dispatchConsoleCommand(command)
            context.assertions.logContains(marker, Duration.ofMillis(250))
        }
    }

    // Retries because setblock is dropped with "That position is not loaded" until the chunk is loaded.
    private fun setBlock(context: TestifyContext, position: BlockPosition, block: String) {
        val label = "setup-${position.x}-${position.y}-${position.z}"
        val marker = "TESTIFY_SAMPLE_CHECK $label PASS"
        val coordinates = "${position.x} ${position.y} ${position.z}"
        context.await.untilAsserted(marker, Duration.ofSeconds(10)) {
            context.helper.dispatchConsoleCommand("setblock $coordinates $block")
            context.helper.dispatchConsoleCommand("samplecheck block $label $coordinates $block")
            context.assertions.logContains(marker, Duration.ofMillis(250))
        }
    }

    private fun spawnEntity(context: TestifyContext, label: String, x: Double, y: Double, z: Double): Int {
        val marker = "TESTIFY_SAMPLE_ENTITY $label "
        context.helper.dispatchConsoleCommand("sampleentity $label $x $y $z")
        val line = context.console.awaitLineContaining(marker, Duration.ofSeconds(10))
            ?: throw AssertionError("Expected server log to contain '$marker'.")
        return Regex("TESTIFY_SAMPLE_ENTITY ${Regex.escape(label)} (\\d+)")
            .find(line)
            ?.groupValues
            ?.get(1)
            ?.toInt()
            ?: throw AssertionError("Could not parse entity id from '$line'.")
    }

    companion object {
        @JvmStatic
        fun realTestsEnabled(): Boolean =
            System.getProperty("testify.realTests").equals("true", ignoreCase = true) ||
                System.getenv("TESTIFY_REAL_TESTS").equals("true", ignoreCase = true)
    }
}
