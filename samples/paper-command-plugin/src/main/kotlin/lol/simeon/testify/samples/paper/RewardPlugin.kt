package lol.simeon.testify.samples.paper

import org.bukkit.Material
import org.bukkit.command.Command
import org.bukkit.command.CommandSender
import org.bukkit.command.TabExecutor
import org.bukkit.entity.Player
import org.bukkit.inventory.ItemStack
import org.bukkit.plugin.java.JavaPlugin

class RewardPlugin : JavaPlugin(), TabExecutor {
    override fun onEnable() {
        getCommand("reward")?.setExecutor(this)
    }

    override fun onCommand(
        sender: CommandSender,
        command: Command,
        label: String,
        args: Array<out String>,
    ): Boolean {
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

    override fun onTabComplete(
        sender: CommandSender,
        command: Command,
        alias: String,
        args: Array<out String>,
    ): List<String> = emptyList()

    companion object {
        const val REWARD_PERMISSION = "testify.reward"
    }
}
