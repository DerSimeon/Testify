package lol.simeon.testify.harness.console

import java.time.Duration

internal class ExternalServerConsole : ServerConsole {
    override fun send(command: String): Unit {
        error("Console commands are unavailable for external servers. Use a managed server or a helper plugin.")
    }

    override fun lines(): List<String> = emptyList()

    override fun awaitLineContaining(fragment: String, timeout: Duration): String? = null
}
