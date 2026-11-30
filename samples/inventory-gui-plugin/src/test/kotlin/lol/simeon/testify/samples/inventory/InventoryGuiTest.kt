package lol.simeon.testify.samples.inventory

import lol.simeon.testify.core.model.Hand
import lol.simeon.testify.junit.TestifyContext
import lol.simeon.testify.junit.TestifyServer
import org.junit.jupiter.api.Test

@TestifyServer(
    // Accepts https://aka.ms/MinecraftEULA for the managed test server.
    acceptEula = true,
    serverJar = "local/paper-server.jar",
    plugins = ["build/libs/inventory-gui-plugin.jar"],
)
class InventoryGuiTest {
    @Test
    fun `player can open the plugin menu`(context: TestifyContext) {
        val bot = context.connectBot("MenuBot")

        bot.command("menu")
        bot.useHeldItem(Hand.MAIN)
    }
}
