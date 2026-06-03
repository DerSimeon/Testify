package lol.simeon.testify.junit

import kotlin.test.Test
import kotlin.test.assertFailsWith
import lol.simeon.testify.core.model.MinecraftVersion
import lol.simeon.testify.core.model.ServerAddress

class TestifyExtensionProgrammaticTest {
    @Test
    fun `programmatic external extension requires active junit context`() {
        val extension = TestifyExtension.external(
            address = ServerAddress("localhost", 25566),
            version = MinecraftVersion.V26_1_2,
            botNamePrefix = "Bot",
        )

        assertFailsWith<IllegalStateException> {
            extension.context()
        }
        assertFailsWith<IllegalStateException> {
            extension.bot()
        }
        assertFailsWith<IllegalStateException> {
            extension.connectBot()
        }
    }
}
