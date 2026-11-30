package lol.simeon.testify.helper.paper

import org.bukkit.block.Block
import org.bukkit.entity.Player
import org.bukkit.permissions.PermissionAttachment
import org.bukkit.plugin.java.JavaPlugin
import lol.simeon.testify.core.model.BlockPosition
import lol.simeon.testify.helper.api.HelperCapability
import lol.simeon.testify.helper.api.HelperEvent
import lol.simeon.testify.helper.api.HelperEventType
import lol.simeon.testify.helper.api.InventorySnapshot
import lol.simeon.testify.helper.api.ItemSnapshot
import lol.simeon.testify.helper.api.LocationSnapshot
import lol.simeon.testify.helper.api.PlayerSnapshot
import lol.simeon.testify.helper.backend.HelperBackend

/**
 * Paper/Bukkit helper backend that exposes live server state to Testify tests.
 */
internal class BukkitHelperBackend(
    private val plugin: JavaPlugin,
) : HelperBackend {
    private val recordedEvents = mutableListOf<HelperEvent>()
    private val attachments = linkedMapOf<String, PermissionAttachment>()

    override val capabilities: Set<HelperCapability> = HelperCapability.entries.toSet()

    override fun record(event: HelperEvent) {
        synchronized(recordedEvents) {
            recordedEvents += event
        }
    }

    override fun events(): List<HelperEvent> =
        synchronized(recordedEvents) { recordedEvents.toList() }

    override fun setPlayer(snapshot: PlayerSnapshot) {
        snapshot.permissions.forEach { permission -> grantPermission(snapshot.name, permission) }
    }

    override fun player(name: String): PlayerSnapshot? =
        plugin.server.getPlayerExact(name)?.toSnapshot()

    override fun dispatchConsoleCommand(command: String) {
        require(command.isNotBlank()) { "Console command cannot be blank." }
        plugin.server.dispatchCommand(plugin.server.consoleSender, command)
        record(HelperEvent(HelperEventType.COMMAND, "console", command))
    }

    override fun grantPermission(playerName: String, permission: String) {
        val player = requirePlayer(playerName)
        attachments.getOrPut(playerName) { player.addAttachment(plugin) }.setPermission(permission, true)
        player.recalculatePermissions()
    }

    override fun revokePermission(playerName: String, permission: String) {
        attachments[playerName]?.unsetPermission(permission)
        plugin.server.getPlayerExact(playerName)?.recalculatePermissions()
    }

    override fun blockState(world: String?, position: BlockPosition): String =
        block(world, position).blockData.asString

    override fun setBlockState(world: String?, position: BlockPosition, state: String) {
        block(world, position).blockData = plugin.server.createBlockData(state)
    }

    private fun block(world: String?, position: BlockPosition): Block {
        val target = if (world == null) plugin.server.worlds.first() else plugin.server.getWorld(world)
        return requireNotNull(target) { "World '$world' is not loaded." }
            .getBlockAt(position.x, position.y, position.z)
    }

    override fun reset() {
        synchronized(recordedEvents) { recordedEvents.clear() }
        attachments.forEach { (name, attachment) ->
            plugin.server.getPlayerExact(name)?.removeAttachment(attachment)
        }
        attachments.clear()
    }

    private fun requirePlayer(name: String): Player =
        requireNotNull(plugin.server.getPlayerExact(name)) { "Player '$name' is not online." }

    private fun Player.toSnapshot(): PlayerSnapshot =
        PlayerSnapshot(
            uuid = uniqueId,
            name = name,
            location = LocationSnapshot(location.world.name, location.x, location.y, location.z),
            inventory = InventorySnapshot(
                inventory.contents
                    .mapIndexedNotNull { slot, item -> item?.let { slot to ItemSnapshot(it.type.name, it.amount) } }
                    .toMap(),
            ),
            permissions = effectivePermissions.map { it.permission }.toSet(),
            op = isOp,
        )
}
