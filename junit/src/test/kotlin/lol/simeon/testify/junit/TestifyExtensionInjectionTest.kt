package lol.simeon.testify.junit

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import lol.simeon.testify.harness.artifact.TestArtifacts
import lol.simeon.testify.harness.console.ServerConsole
import lol.simeon.testify.harness.lifecycle.ServerLifecycle
import lol.simeon.testify.harness.server.ManagedServer
import lol.simeon.testify.helper.session.HelperSession

@TestifyServer(lifecycle = ServerLifecycle.EXTERNAL, port = 25565, botNamePrefix = "Jux")
class TestifyExtensionInjectionTest {
    @Test
    fun `injects context and external server into normal junit tests`(
        context: TestifyContext,
        server: ManagedServer,
        console: ServerConsole,
        artifacts: TestArtifacts,
        helper: HelperSession,
    ) {
        assertEquals("127.0.0.1", context.address.host)
        assertEquals(server.address, context.address)
        assertEquals(console, context.console)
        assertEquals(artifacts, context.artifacts)
        assertEquals("Jux01", context.bot().profile.name)
        assertNotNull(helper)
    }
}
