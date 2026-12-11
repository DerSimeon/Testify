package lol.simeon.testify.samples.paper

import io.papermc.paper.event.player.AsyncChatEvent
import io.papermc.paper.event.player.PlayerArmSwingEvent
import io.papermc.paper.event.player.PrePlayerAttackEntityEvent
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer
import org.bukkit.Location
import org.bukkit.Material
import org.bukkit.block.Chest
import org.bukkit.command.Command
import org.bukkit.command.CommandSender
import org.bukkit.command.TabExecutor
import org.bukkit.entity.ArmorStand
import org.bukkit.entity.EntityType
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.block.Action
import org.bukkit.event.block.BlockBreakEvent
import org.bukkit.event.block.BlockPlaceEvent
import org.bukkit.event.inventory.InventoryOpenEvent
import org.bukkit.event.player.PlayerAnimationEvent
import org.bukkit.event.player.PlayerCommandPreprocessEvent
import org.bukkit.event.player.PlayerInteractEntityEvent
import org.bukkit.event.player.PlayerInteractEvent
import org.bukkit.event.player.PlayerInputEvent
import org.bukkit.event.player.PlayerItemHeldEvent
import org.bukkit.event.player.PlayerJoinEvent
import org.bukkit.event.player.PlayerQuitEvent
import org.bukkit.event.player.PlayerMoveEvent
import org.bukkit.event.player.PlayerToggleSneakEvent
import org.bukkit.inventory.ItemStack
import org.bukkit.plugin.java.JavaPlugin

class RewardPlugin : JavaPlugin(), TabExecutor, Listener {
    private val observedEvents = mutableMapOf<String, MutableList<String>>()

    override fun onEnable() {
        getCommand("reward")?.setExecutor(this)
        getCommand("samplecheck")?.setExecutor(this)
        getCommand("sampleentity")?.setExecutor(this)
        getCommand("sampleclear")?.setExecutor(this)
        getCommand("sampletab")?.setExecutor(this)
        server.pluginManager.registerEvents(this, this)
    }

    override fun onCommand(
        sender: CommandSender,
        command: Command,
        label: String,
        args: Array<out String>,
    ): Boolean = when (command.name.lowercase()) {
        "reward" -> reward(sender)
        "samplecheck" -> sampleCheck(sender, args)
        "sampleentity" -> sampleEntity(args)
        "sampleclear" -> sampleClear(args)
        "sampletab" -> sampleTab(args)
        else -> false
    }

    private fun reward(sender: CommandSender): Boolean {
        if (sender !is Player) {
            sender.sendMessage("Only players can receive rewards.")
            return true
        }
        if (!sender.hasPermission(REWARD_PERMISSION)) {
            sender.sendMessage("You do not have permission to claim this reward.")
            return true
        }
        sender.inventory.addItem(ItemStack(Material.DIAMOND, 1))
        sender.sendMessage("Reward granted: diamond")
        return true
    }

    private fun sampleEntity(args: Array<out String>): Boolean {
        if (args.size != ENTITY_ARGS) {
            return false
        }
        val label = args[0]
        val world = server.getWorld(WORLD_NAME) ?: error("World '$WORLD_NAME' is not loaded.")
        val location = Location(world, args[1].toDouble(), args[2].toDouble(), args[3].toDouble())
        val armorStand = world.spawnEntity(location, EntityType.ARMOR_STAND) as ArmorStand
        armorStand.addScoreboardTag(label)
        armorStand.isInvisible = false
        armorStand.isInvulnerable = true
        // Without gravity it stays within the bot's reach instead of falling to the random terrain below.
        armorStand.setGravity(false)
        logger.info("TESTIFY_SAMPLE_ENTITY $label ${armorStand.entityId}")
        return true
    }

    /** Vanilla has no command for the tab-list header and footer, so tests set them through the API. */
    private fun sampleTab(args: Array<out String>): Boolean {
        if (args.size != TAB_ARGS) {
            return false
        }
        onlinePlayer(args[0]).sendPlayerListHeaderAndFooter(Component.text(args[1]), Component.text(args[2]))
        return true
    }

    private fun sampleClear(args: Array<out String>): Boolean {
        if (args.size > 1) {
            return false
        }
        synchronized(observedEvents) {
            if (args.isEmpty()) {
                observedEvents.clear()
            } else {
                val suffix = ":${args[0].lowercase()}"
                observedEvents.keys.removeIf { it.endsWith(suffix) }
            }
        }
        return true
    }

    private fun sampleCheck(sender: CommandSender, args: Array<out String>): Boolean {
        if (args.size < MIN_SAMPLE_CHECK_ARGS) {
            sender.sendMessage("Usage: /samplecheck <block|chest|event|noevent|pose|held|location|sneaking> <label> ...")
            return false
        }
        return runCatching {
            when (args[0].lowercase()) {
                "block" -> checkBlock(args)
                "chest" -> checkChest(args)
                "event" -> checkEvent(args)
                "noevent" -> checkNoEvent(args)
                "pose" -> checkPose(args)
                "held" -> checkHeldSlot(args)
                "location" -> checkLocation(args)
                "sneaking" -> checkSneaking(args)
                else -> error("Unknown samplecheck kind '${args[0]}'.")
            }
        }.fold(
            onSuccess = { label ->
                logger.info("TESTIFY_SAMPLE_CHECK $label PASS")
                true
            },
            onFailure = { failure ->
                logger.warning("TESTIFY_SAMPLE_CHECK ${args.getOrElse(1) { "unknown" }} FAIL: ${failure.message}")
                false
            },
        )
    }

    private fun checkBlock(args: Array<out String>): String {
        require(args.size == BLOCK_CHECK_ARGS) { "Usage: /samplecheck block <label> <x> <y> <z> <material>" }
        val label = args[1]
        val block = worldBlockAt(args[2].toInt(), args[3].toInt(), args[4].toInt())
        val expected = Material.matchMaterial(args[5]) ?: error("Unknown material '${args[5]}'.")
        require(block.type == expected) { "Expected ${block.location} to be $expected but was ${block.type}." }
        return label
    }

    private fun checkChest(args: Array<out String>): String {
        require(args.size == CHEST_CHECK_ARGS) {
            "Usage: /samplecheck chest <label> <x> <y> <z> <slot> <material> <amount>"
        }
        val label = args[1]
        val block = worldBlockAt(args[2].toInt(), args[3].toInt(), args[4].toInt())
        val chest = block.state as? Chest ?: error("Expected ${block.location} to be a chest but was ${block.type}.")
        val slot = args[5].toInt()
        val expected = Material.matchMaterial(args[6]) ?: error("Unknown material '${args[6]}'.")
        val expectedAmount = args[7].toInt()
        val actual = chest.blockInventory.getItem(slot)
        val actualType = actual?.type ?: Material.AIR
        val actualAmount = actual?.amount ?: 0
        require(actualType == expected && actualAmount == expectedAmount) {
            "Expected chest slot $slot to be $expected x$expectedAmount but was $actualType x$actualAmount."
        }
        return label
    }

    private fun checkEvent(args: Array<out String>): String {
        require(args.size >= EVENT_CHECK_ARGS) { "Usage: /samplecheck event <label> <kind> <player> <minCount> [contains...]" }
        val label = args[1]
        val events = observed(args[2], args[3])
        val minCount = args[4].toInt()
        val contains = args.drop(5).joinToString(" ")
        require(events.size >= minCount) { "Expected at least $minCount ${args[2]} events for ${args[3]} but saw ${events.size}." }
        if (contains.isNotBlank()) {
            require(events.any { contains in it }) { "Expected ${args[2]} event for ${args[3]} containing '$contains' but saw $events." }
        }
        return label
    }

    private fun checkNoEvent(args: Array<out String>): String {
        require(args.size == NO_EVENT_CHECK_ARGS) { "Usage: /samplecheck noevent <label> <kind> <player>" }
        val label = args[1]
        val events = observed(args[2], args[3])
        require(events.isEmpty()) { "Expected no ${args[2]} events for ${args[3]} but saw $events." }
        return label
    }

    private fun checkPose(args: Array<out String>): String {
        require(args.size == POSE_CHECK_ARGS) { "Usage: /samplecheck pose <label> <player> <yaw> <pitch> <tolerance>" }
        val label = args[1]
        val player = onlinePlayer(args[2])
        val expectedYaw = args[3].toFloat()
        val expectedPitch = args[4].toFloat()
        val tolerance = args[5].toFloat()
        require(kotlin.math.abs(player.location.yaw - expectedYaw) <= tolerance) {
            "Expected yaw $expectedYaw +/- $tolerance but was ${player.location.yaw}."
        }
        require(kotlin.math.abs(player.location.pitch - expectedPitch) <= tolerance) {
            "Expected pitch $expectedPitch +/- $tolerance but was ${player.location.pitch}."
        }
        return label
    }

    private fun checkLocation(args: Array<out String>): String {
        require(args.size == LOCATION_CHECK_ARGS) {
            "Usage: /samplecheck location <label> <player> <x> <y> <z> <tolerance>"
        }
        val label = args[1]
        val player = onlinePlayer(args[2])
        val expected = Location(player.world, args[3].toDouble(), args[4].toDouble(), args[5].toDouble())
        val tolerance = args[6].toDouble()
        require(player.location.distance(expected) <= tolerance) {
            "Expected ${player.name} near $expected +/- $tolerance but was ${player.location}."
        }
        return label
    }

    private fun checkHeldSlot(args: Array<out String>): String {
        require(args.size == HELD_CHECK_ARGS) { "Usage: /samplecheck held <label> <player> <slot>" }
        val label = args[1]
        val player = onlinePlayer(args[2])
        val expected = args[3].toInt()
        require(player.inventory.heldItemSlot == expected) {
            "Expected held slot $expected but was ${player.inventory.heldItemSlot}."
        }
        return label
    }

    private fun checkSneaking(args: Array<out String>): String {
        require(args.size == SNEAKING_CHECK_ARGS) { "Usage: /samplecheck sneaking <label> <player> <true|false>" }
        val label = args[1]
        val player = onlinePlayer(args[2])
        val expected = args[3].toBooleanStrict()
        require(player.isSneaking == expected) { "Expected sneaking=$expected but was ${player.isSneaking}." }
        return label
    }

    @EventHandler
    fun onJoin(event: PlayerJoinEvent) {
        record("join", event.player.name, "joined ${event.player.locale()}")
    }

    @EventHandler
    fun onQuit(event: PlayerQuitEvent) {
        record("quit", event.player.name, "quit")
    }

    @EventHandler
    fun onChat(event: AsyncChatEvent) {
        val message = PlainTextComponentSerializer.plainText().serialize(event.message())
        record("chat", event.player.name, message)
    }

    @EventHandler
    fun onCommand(event: PlayerCommandPreprocessEvent) {
        record("command", event.player.name, event.message.removePrefix("/"))
    }

    @EventHandler
    fun onInteract(event: PlayerInteractEvent) {
        val player = event.player.name
        val item = event.item?.type?.name ?: Material.AIR.name
        if (event.action == Action.RIGHT_CLICK_AIR && event.item != null) {
            record("use-item", player, item)
        }
        val block = event.clickedBlock
        if (block != null) {
            record("interact-block", player, "${event.action}:${block.type}:${block.x},${block.y},${block.z}:$item")
        }
    }

    @EventHandler
    fun onEntityInteract(event: PlayerInteractEntityEvent) {
        record("interact-entity", event.player.name, event.rightClicked.entityId.toString())
    }

    @EventHandler
    fun onAttack(event: PrePlayerAttackEntityEvent) {
        record("attack", event.player.name, event.attacked.entityId.toString())
    }

    @EventHandler
    fun onAnimation(event: PlayerAnimationEvent) {
        val hand = (event as? PlayerArmSwingEvent)?.hand?.name
        record("swing", event.player.name, "${event.animationType}:$hand")
    }

    @EventHandler
    fun onInventoryOpen(event: InventoryOpenEvent) {
        val player = event.player as? Player ?: return
        record("open-inventory", player.name, event.inventory.type.name)
    }

    @EventHandler
    fun onHeldSlot(event: PlayerItemHeldEvent) {
        record("held-slot", event.player.name, event.newSlot.toString())
    }

    @EventHandler
    fun onSneak(event: PlayerToggleSneakEvent) {
        record("sneak", event.player.name, event.isSneaking.toString())
    }

    @EventHandler
    fun onInput(event: PlayerInputEvent) {
        val input = event.input
        val flags = buildList {
            if (input.isForward) add("forward")
            if (input.isBackward) add("backward")
            if (input.isLeft) add("left")
            if (input.isRight) add("right")
            if (input.isJump) add("jump")
            if (input.isSneak) add("sneak")
            if (input.isSprint) add("sprint")
        }
        record("input", event.player.name, flags.ifEmpty { listOf("none") }.joinToString(","))
    }

    @EventHandler
    fun onMove(event: PlayerMoveEvent) {
        val fromY = event.from.y
        val toY = event.to.y
        if (toY > fromY + MOVE_UP_DELTA) {
            record("move-up", event.player.name, toY.toString())
        }
    }

    @EventHandler
    fun onBlockPlace(event: BlockPlaceEvent) {
        val block = event.block
        record("block-place", event.player.name, "${block.type}:${block.x},${block.y},${block.z}")
    }

    @EventHandler
    fun onBlockBreak(event: BlockBreakEvent) {
        val block = event.block
        record("block-break", event.player.name, "${block.type}:${block.x},${block.y},${block.z}")
    }

    override fun onTabComplete(
        sender: CommandSender,
        command: Command,
        alias: String,
        args: Array<out String>,
    ): List<String> = emptyList()

    private fun record(kind: String, player: String, message: String) {
        synchronized(observedEvents) {
            observedEvents.getOrPut(eventKey(kind, player)) { mutableListOf() } += message
        }
    }

    private fun observed(kind: String, player: String): List<String> =
        synchronized(observedEvents) { observedEvents[eventKey(kind, player)]?.toList().orEmpty() }

    private fun eventKey(kind: String, player: String): String = "${kind.lowercase()}:${player.lowercase()}"

    private fun worldBlockAt(x: Int, y: Int, z: Int) =
        server.getWorld(WORLD_NAME)?.getBlockAt(x, y, z) ?: error("World '$WORLD_NAME' is not loaded.")

    private fun onlinePlayer(name: String): Player =
        server.getPlayerExact(name) ?: error("Player '$name' is not online.")

    companion object {
        const val REWARD_PERMISSION = "testify.reward"
        private const val WORLD_NAME = "world"
        private const val MIN_SAMPLE_CHECK_ARGS = 2
        private const val BLOCK_CHECK_ARGS = 6
        private const val CHEST_CHECK_ARGS = 8
        private const val EVENT_CHECK_ARGS = 5
        private const val NO_EVENT_CHECK_ARGS = 4
        private const val POSE_CHECK_ARGS = 6
        private const val HELD_CHECK_ARGS = 4
        private const val LOCATION_CHECK_ARGS = 7
        private const val SNEAKING_CHECK_ARGS = 4
        private const val ENTITY_ARGS = 4
        private const val TAB_ARGS = 3
        private const val MOVE_UP_DELTA = 0.05
        private const val MOVE_DELTA_SQUARED = 0.0001
    }
}
