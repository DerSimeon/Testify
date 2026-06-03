package lol.simeon.testify.suite.junit

import kotlin.test.Test
import kotlin.test.assertEquals
import lol.simeon.testify.core.model.MinecraftVersion
import lol.simeon.testify.core.model.ServerAddress
import org.junit.jupiter.api.extension.RegisterExtension

class TestifyExtensionRegisterTest {
    @JvmField
    @RegisterExtension
    val testify: TestifyExtension = TestifyExtension.server(
        address = ServerAddress("127.0.0.1", 25567),
        version = MinecraftVersion.V26_1_2,
        botNamePrefix = "Reg",
    )

    @Test
    fun `register extension exposes convenience methods`() {
        assertEquals(MinecraftVersion.V26_1_2, testify.context().version)
        assertEquals("Reg01", testify.bot().profile.name)
        assertEquals("NamedBot", testify.bot("NamedBot").profile.name)
    }
}
