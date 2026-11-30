package lol.simeon.testify.harness.console

import java.time.Duration
import java.util.UUID

/**
 * Server console for commands and captured output.
 *
 * A managed server keeps the same console across `stop()` and `start()`, so an injected console follows restarts.
 */
public interface ServerConsole {
    /** Sends [command] to the running server; throws [IllegalStateException] while a managed server is stopped. */
    public fun send(command: String): Unit

    /**
     * Sends [command] and waits until the server has processed it, by sending a `say` marker after it and waiting
     * for the marker to be logged. Work the command hands to other threads or later ticks is not covered.
     */
    public fun sendAndAwait(command: String, timeout: Duration = Duration.ofSeconds(10)): Unit {
        val marker = "testify-sync-${UUID.randomUUID()}"
        send(command)
        send("say $marker")
        checkNotNull(awaitLineContaining(marker, timeout)) {
            "Console command '$command' did not finish within $timeout."
        }
    }

    /** Returns every captured output line, including lines from earlier runs of a restarted server. */
    public fun lines(): List<String>

    /** Waits for a line containing [fragment] (case-insensitive) from the current server run, or returns null. */
    public fun awaitLineContaining(fragment: String, timeout: Duration = Duration.ofSeconds(10)): String?
}
