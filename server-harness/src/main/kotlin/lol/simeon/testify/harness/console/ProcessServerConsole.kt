package lol.simeon.testify.harness.console

import java.io.BufferedWriter
import java.time.Duration
import lol.simeon.testify.harness.logging.ServerLogBuffer

internal class ProcessServerConsole(
    private val input: BufferedWriter,
    private val logs: ServerLogBuffer,
) : ServerConsole {
    override fun send(command: String): Unit {
        input.write(command)
        input.newLine()
        input.flush()
    }

    override fun lines(): List<String> = logs.lines()

    override fun awaitLineContaining(fragment: String, timeout: Duration): String? =
        logs.awaitLineContaining(fragment, timeout)
}
