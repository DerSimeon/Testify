package lol.simeon.testify.junit

import java.time.Duration
import lol.simeon.testify.harness.console.ServerConsole

class FakeServerConsole(
    private val output: MutableList<String> = mutableListOf(),
) : ServerConsole {
    val commands: MutableList<String> = mutableListOf()

    override fun send(command: String) {
        commands += command
    }

    override fun lines(): List<String> = output.toList()

    override fun awaitLineContaining(fragment: String, timeout: Duration): String? =
        output.firstOrNull { it.contains(fragment) }

    fun emit(line: String) {
        output += line
    }
}
