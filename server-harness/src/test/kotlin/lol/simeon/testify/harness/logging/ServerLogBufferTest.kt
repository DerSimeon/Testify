package lol.simeon.testify.harness.logging

import java.time.Duration
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ServerLogBufferTest {
    @Test
    fun `awaits lines written by another thread`() {
        val buffer = ServerLogBuffer()

        thread(start = true) {
            Thread.sleep(25)
            buffer.append("Done (0.1s)! For help, type \"help\"")
        }

        val line = buffer.awaitLineContaining("done", Duration.ofSeconds(1))

        assertEquals("Done (0.1s)! For help, type \"help\"", line)
    }

    @Test
    fun `returns null when a line never appears`() {
        val buffer = ServerLogBuffer()

        assertNull(buffer.awaitLineContaining("missing", Duration.ofMillis(10)))
    }
}
