package lol.simeon.testify.suite.junit

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import lol.simeon.testify.core.model.MinecraftVersion
import lol.simeon.testify.core.model.ServerAddress

class TestifyContextTest {
    @Test
    fun `with bot can create disconnected bots for ordinary unit tests`() {
        val context = TestifyContext(
            TestifyConfig(
                address = ServerAddress("127.0.0.1", 25568),
                version = MinecraftVersion.V1_21_11,
                botNamePrefix = "Ctx",
            ),
        )

        val name = context.withBot(connect = false) {
            profile.name
        }

        assertEquals("Ctx01", name)
    }

    @Test
    fun `config rejects blank bot prefix`() {
        assertFailsWith<IllegalArgumentException> {
            TestifyConfig(botNamePrefix = "")
        }
    }
}
