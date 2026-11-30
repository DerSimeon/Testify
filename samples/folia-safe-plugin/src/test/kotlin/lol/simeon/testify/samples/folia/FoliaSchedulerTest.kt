package lol.simeon.testify.samples.folia

import lol.simeon.testify.harness.platform.TestifyPlatform
import lol.simeon.testify.junit.TestifyContext
import lol.simeon.testify.junit.TestifyServer
import org.junit.jupiter.api.Test

@TestifyServer(
    // Accepts https://aka.ms/MinecraftEULA for the managed test server.
    acceptEula = true,
    platform = TestifyPlatform.FOLIA,
    serverJar = "local/folia-server.jar",
    plugins = ["build/libs/folia-safe-plugin.jar"],
)
class FoliaSchedulerTest {
    @Test
    fun `region safe task updates the player state`(context: TestifyContext) {
        val bot = context.connectBot("FoliaBot")

        bot.command("regional-task")

        context.assertions.logContains("regional task complete")
    }
}
