package lol.simeon.testify.samples.paper

import lol.simeon.testify.junit.TestifyContext
import lol.simeon.testify.junit.TestifyServer
import lol.simeon.testify.junit.shouldReceiveChatContaining
import org.junit.jupiter.api.condition.EnabledIf
import org.junit.jupiter.api.Test

@TestifyServer(
    // Accepts https://aka.ms/MinecraftEULA for the managed test server.
    acceptEula = true,
    plugins = ["build/libs/paper-command-plugin.jar"],
    helperPlugin = true,
)
@EnabledIf("realTestsEnabled")
class RewardCommandTest {
    @Test
    fun `reward command grants an item to a permitted player`(context: TestifyContext) {
        val bot = context.connectBot("RewardBot")
        context.helper.grantPermission("RewardBot", RewardPlugin.REWARD_PERMISSION)

        bot.command("reward")

        bot.shouldReceiveChatContaining("Reward granted")
        context.assertions.playerInventoryContains("RewardBot", "DIAMOND")
    }

    @Test
    fun `reward command denies players without permission`(context: TestifyContext) {
        val bot = context.connectBot("DeniedBot")
        context.helper.revokePermission("DeniedBot", RewardPlugin.REWARD_PERMISSION)

        bot.command("reward")

        bot.shouldReceiveChatContaining("do not have permission")
        context.assertions.playerInventoryDoesNotContain("DeniedBot", "DIAMOND")
    }

    companion object {
        @JvmStatic
        fun realTestsEnabled(): Boolean =
            System.getProperty("testify.realTests").equals("true", ignoreCase = true) ||
                System.getenv("TESTIFY_REAL_TESTS").equals("true", ignoreCase = true)
    }
}
