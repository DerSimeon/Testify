package lol.simeon.testify.harness.console

import java.time.Duration

public interface ServerConsole {
    public fun send(command: String): Unit
    public fun lines(): List<String>
    public fun awaitLineContaining(fragment: String, timeout: Duration = Duration.ofSeconds(10)): String?
}
