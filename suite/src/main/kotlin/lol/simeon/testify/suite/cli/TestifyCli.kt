package lol.simeon.testify.suite.cli

import java.util.concurrent.Callable
import kotlin.system.exitProcess
import picocli.CommandLine
import picocli.CommandLine.Command

@Command(
    name = "testify",
    mixinStandardHelpOptions = true,
    version = ["Testify 1.0.0"],
    description = ["Minecraft plugin testing suite."],
    subcommands = [StatusCommand::class, RunCommand::class],
)
public class TestifyCli : Callable<Int> {
    public override fun call(): Int {
        CommandLine(this).usage(System.out)
        return 0
    }
}

@Suppress("SpreadOperator")
public fun main(args: Array<String>): Unit {
    exitProcess(CommandLine(TestifyCli()).execute(*args))
}
