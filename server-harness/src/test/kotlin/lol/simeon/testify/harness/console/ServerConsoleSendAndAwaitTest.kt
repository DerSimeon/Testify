package lol.simeon.testify.harness.console

import java.time.Duration
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class ServerConsoleSendAndAwaitTest {
    @Test
    fun `sends the command and then waits for its own marker`() {
        val console = ScriptedConsole(echoes = true)

        console.sendAndAwait("time set day")
        console.sendAndAwait("time set night")

        assertEquals("time set day", console.sent[0])
        assertTrue(console.sent[1].startsWith("say testify-sync-"), console.sent[1])
        assertTrue(console.sent[1] != console.sent[3], "each call needs a fresh marker")
    }

    @Test
    fun `fails when the marker never appears`() {
        val console = ScriptedConsole(echoes = false)

        val failure = assertFailsWith<IllegalStateException> {
            console.sendAndAwait("time set day", Duration.ofMillis(10))
        }

        assertTrue("time set day" in failure.message.orEmpty(), failure.message)
    }

    private class ScriptedConsole(private val echoes: Boolean) : ServerConsole {
        val sent = mutableListOf<String>()

        override fun send(command: String) {
            sent += command
        }

        override fun lines(): List<String> =
            if (echoes) sent.filter { it.startsWith("say ") }.map { "[Server] ${it.removePrefix("say ")}" }
            else emptyList()

        override fun awaitLineContaining(fragment: String, timeout: Duration): String? =
            lines().firstOrNull { fragment in it }
    }
}
