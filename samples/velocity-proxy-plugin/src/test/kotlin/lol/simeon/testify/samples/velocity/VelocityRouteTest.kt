package lol.simeon.testify.samples.velocity

import lol.simeon.testify.harness.platform.TestifyPlatform
import lol.simeon.testify.junit.TestifyContext
import lol.simeon.testify.junit.TestifyServer
import org.junit.jupiter.api.Test

@TestifyServer(
    platform = TestifyPlatform.VELOCITY,
    serverJar = "local/velocity-proxy.jar",
    plugins = ["build/libs/velocity-proxy-plugin.jar"],
)
class VelocityRouteTest {
    @Test
    fun `proxy command routes the player to the expected backend`(context: TestifyContext) {
        val bot = context.connectBot("ProxyBot")

        bot.command("hub")

        context.assertions.logContains("ProxyBot routed to hub")
    }
}
