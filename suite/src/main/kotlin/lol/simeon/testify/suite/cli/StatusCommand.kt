package lol.simeon.testify.suite.cli

import java.util.concurrent.Callable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import lol.simeon.testify.client.MinecraftClient
import lol.simeon.testify.core.model.MinecraftVersion
import lol.simeon.testify.core.model.ServerAddress
import picocli.CommandLine.Command
import picocli.CommandLine.Option

@Command(name = "status", mixinStandardHelpOptions = true, description = ["Read server status."])
public class StatusCommand : Callable<Int> {
    @Option(names = ["--host"], defaultValue = "localhost")
    public lateinit var host: String

    @Option(names = ["--port"], defaultValue = "25565")
    public var port: Int = ServerAddress.DEFAULT_PORT

    @Option(names = ["--version"], required = true)
    public lateinit var version: String

    public override fun call(): Int {
        val address = ServerAddress(host, port)
        val response = MinecraftClient().status(address, MinecraftVersion.parse(version))
        println(json.encodeToString(response))
        return 0
    }

    private companion object {
        private val json = Json {
            prettyPrint = true
            ignoreUnknownKeys = true
        }
    }
}
