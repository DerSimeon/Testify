package lol.simeon.testify.samples.paper

import lol.simeon.testify.harness.platform.TestifyPlatform
import lol.simeon.testify.junit.TestifyContext
import lol.simeon.testify.junit.TestifyServer
import lol.simeon.testify.junit.shouldReceiveChatContaining
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.condition.EnabledIf

@TestifyServer(
    // Accepts https://aka.ms/MinecraftEULA for the managed test server.
    acceptEula = true,
    platform = TestifyPlatform.PURPUR,
    version = "26.3",
    plugins = ["build/libs/paper-command-plugin.jar"],
    helperPlugin = true,
)
@EnabledIf("realTestsEnabled")
class RewardCommandPurpurSmokeTest {
    @Test
    fun `reward command works on purpur smoke runtime`(context: TestifyContext) {
        val bot = context.connectBot("PurpurBot")
        context.helper.grantPermission("PurpurBot", RewardPlugin.REWARD_PERMISSION)

        bot.command("reward")

        bot.shouldReceiveChatContaining("Reward granted")
        context.assertions.playerInventoryContains("PurpurBot", "DIAMOND")
    }

    companion object {
        @JvmStatic
        fun realTestsEnabled(): Boolean =
            System.getProperty("testify.realTests").equals("true", ignoreCase = true) ||
                System.getenv("TESTIFY_REAL_TESTS").equals("true", ignoreCase = true)
    }
}
