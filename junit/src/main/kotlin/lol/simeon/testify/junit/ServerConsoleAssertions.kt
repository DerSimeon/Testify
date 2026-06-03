package lol.simeon.testify.junit

import java.time.Duration
import lol.simeon.testify.harness.console.ServerConsole

public fun ServerConsole.shouldLogContaining(fragment: String, timeout: Duration = Duration.ofSeconds(10)): Unit {
    val line = awaitLineContaining(fragment, timeout)
    if (line == null) {
        throw AssertionError("Expected server log to contain '$fragment'.")
    }
}
