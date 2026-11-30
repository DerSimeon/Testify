package lol.simeon.testify.samples.paper

import lol.simeon.testify.junit.TestifyContext
import lol.simeon.testify.junit.TestifyServer
import lol.simeon.testify.junit.shouldTabComplete
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.condition.EnabledIf

@TestifyServer(
    // Accepts https://aka.ms/MinecraftEULA for the managed test server.
    acceptEula = true,
    plugins = ["build/libs/paper-command-plugin.jar"],
    helperPlugin = true,
)
@EnabledIf("realTestsEnabled")
class TabCompletionTest {
    @Test
    fun `root command completion follows the player's permissions`(context: TestifyContext) {
        val bot = context.connectBot("TabBot")

        // `recipe` is a vanilla operator command, so it only shows up once the player is opped.
        bot.shouldTabComplete("/re", contains = listOf("reward"), excludes = listOf("recipe"))

        context.helper.dispatchConsoleCommand("op ${bot.profile.name}")
        context.await.untilAsserted("operator-only completions") {
            bot.shouldTabComplete("/re", contains = listOf("reward", "recipe"))
        }
    }

    @Test
    fun `argument completion returns dynamic suggestions`(context: TestifyContext) {
        val bot = context.connectBot("TabArgBot")
        context.connectBot("TabPeer")

        bot.shouldTabComplete("/msg ", contains = listOf("TabArgBot", "TabPeer"))
    }

    companion object {
        @JvmStatic
        fun realTestsEnabled(): Boolean =
            System.getProperty("testify.realTests").equals("true", ignoreCase = true) ||
                System.getenv("TESTIFY_REAL_TESTS").equals("true", ignoreCase = true)
    }
}
