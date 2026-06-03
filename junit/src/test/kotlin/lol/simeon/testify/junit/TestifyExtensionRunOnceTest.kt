package lol.simeon.testify.junit

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import lol.simeon.testify.harness.lifecycle.ServerLifecycle
import lol.simeon.testify.harness.server.ManagedServer
import org.junit.jupiter.api.MethodOrderer
import org.junit.jupiter.api.Order
import org.junit.jupiter.api.TestMethodOrder

@TestMethodOrder(MethodOrderer.OrderAnnotation::class)
@TestifyServer(lifecycle = ServerLifecycle.EXTERNAL, port = 25565, runOnce = true)
class TestifyExtensionRunOnceTest {
    @Test
    @Order(1)
    fun `starts shared server resource`(server: ManagedServer) {
        firstServerIdentity = System.identityHashCode(server)

        assertNotNull(firstServerIdentity)
    }

    @Test
    @Order(2)
    fun `reuses shared server resource`(server: ManagedServer) {
        assertEquals(firstServerIdentity, System.identityHashCode(server))
    }

    companion object {
        private var firstServerIdentity: Int? = null
    }
}
