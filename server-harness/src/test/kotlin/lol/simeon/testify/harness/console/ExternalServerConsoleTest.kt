package lol.simeon.testify.harness.console

import java.time.Duration
import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import kotlin.test.assertNull

class ExternalServerConsoleTest {
    @Test
    fun `external console exposes no local command channel`() {
        val console = ExternalServerConsole()

        val failure = assertFailsWith<IllegalStateException> {
            console.send("stop")
        }

        assertTrue(failure.message.orEmpty().contains("external servers"))
        assertTrue(console.lines().isEmpty())
        assertNull(console.awaitLineContaining("ready", Duration.ofMillis(1)))
    }
}
