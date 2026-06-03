package lol.simeon.testify.samples.permissions

import lol.simeon.testify.helper.api.HelperRequest
import lol.simeon.testify.helper.api.HelperRequestType
import lol.simeon.testify.junit.TestifyContext
import lol.simeon.testify.junit.TestifyServer
import org.junit.jupiter.api.Test

@TestifyServer(
    serverJar = "local/paper-server.jar",
    plugins = ["build/libs/permissions-plugin.jar"],
)
class PermissionFlowTest {
    @Test
    fun `console can grant a permission before a player command`(context: TestifyContext) {
        context.console.send("lp user PermBot permission set example.use true")
        context.helper.execute(HelperRequest(HelperRequestType.PING))

        context.connectBot("PermBot").command("example")
    }
}
