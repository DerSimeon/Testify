package lol.simeon.testify.harness.console

import java.io.BufferedWriter
import java.time.Duration
import lol.simeon.testify.harness.logging.ServerLogBuffer

/**
 * Console for a managed server process that stays valid across restarts.
 *
 * The server [attach]es each new process's stdin and [detach]es it on stop, so a console captured before a restart
 * keeps working afterwards.
 */
internal class ProcessServerConsole(
    private val logs: ServerLogBuffer,
) : ServerConsole {
    @Volatile
    private var input: BufferedWriter? = null

    fun attach(writer: BufferedWriter) {
        input = writer
    }

    fun detach() {
        input = null
    }

    override fun send(command: String): Unit {
        val writer = checkNotNull(input) { "Cannot send '$command': the managed server is not running." }
        writer.write(command)
        writer.newLine()
        writer.flush()
    }

    override fun lines(): List<String> = logs.lines()

    override fun awaitLineContaining(fragment: String, timeout: Duration): String? =
        logs.awaitLineContaining(fragment, timeout)
}
