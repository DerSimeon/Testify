package lol.simeon.testify.suite.junit

import kotlin.test.Test
import kotlin.test.assertEquals
import lol.simeon.testify.core.model.MinecraftVersion
import org.junit.jupiter.api.extension.ExtendWith

@TestifyServer(host = "127.0.0.1", port = 25566, version = "1.21.11", botNamePrefix = "Junit")
@ExtendWith(TestifyExtension::class)
class TestifyExtensionInjectionTest {
    @Test
    fun `injects configured context into normal junit test methods`(
        context: TestifyContext,
    ) {
        assertEquals("127.0.0.1", context.address.host)
        assertEquals(25566, context.address.port)
        assertEquals(MinecraftVersion.V1_21_11, context.version)
        assertEquals("Junit01", context.bot().profile.name)
    }
}
