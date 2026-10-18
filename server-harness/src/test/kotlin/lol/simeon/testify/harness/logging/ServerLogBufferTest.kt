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

    @Test
    fun `awaits only lines from the current run`() {
        val buffer = ServerLogBuffer()
        buffer.append("Done (0.1s)! run 1")
        buffer.startRun()
        buffer.append("Booting run 2")

        assertNull(buffer.awaitLineContaining("done", Duration.ofMillis(10)))
        assertEquals(listOf("Booting run 2"), buffer.currentRunLines())
        assertEquals(listOf("Done (0.1s)! run 1", "Booting run 2"), buffer.lines())
    }
}
