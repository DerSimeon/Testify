package lol.simeon.testify.harness.console

import java.time.Duration

/**
 * Server console for commands and captured output.
 *
 * A managed server keeps the same console across `stop()` and `start()`, so an injected console follows restarts.
 */
public interface ServerConsole {
    /** Sends [command] to the running server; throws [IllegalStateException] while a managed server is stopped. */
    public fun send(command: String): Unit

    /** Returns every captured output line, including lines from earlier runs of a restarted server. */
    public fun lines(): List<String>

    /** Waits for a line containing [fragment] (case-insensitive) from the current server run, or returns null. */
    public fun awaitLineContaining(fragment: String, timeout: Duration = Duration.ofSeconds(10)): String?
}
