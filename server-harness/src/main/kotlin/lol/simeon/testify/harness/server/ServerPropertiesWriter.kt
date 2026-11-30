package lol.simeon.testify.harness.server

import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import lol.simeon.testify.harness.config.ManagedServerConfig

internal object ServerPropertiesWriter {
    fun write(config: ManagedServerConfig, directory: Path, port: Int) {
        require(config.properties.eulaAccepted) {
            "Managed servers need the Minecraft EULA (https://aka.ms/MinecraftEULA) to be accepted. " +
                "If you accept it, set @TestifyServer(acceptEula = true), pass --accept-eula to the CLI, " +
                "or set ServerPropertiesConfig(eulaAccepted = true)."
        }
        Files.createDirectories(directory)
        val properties = linkedMapOf(
            "server-ip" to config.network.host,
            "server-port" to port.toString(),
            "online-mode" to config.properties.onlineMode.toString(),
            "white-list" to "false",
            "motd" to "Testify ${config.platform} ${config.version.id}",
            "enable-command-block" to "true",
            "spawn-protection" to "0",
            "view-distance" to "2",
            "simulation-distance" to "2",
            "spawn-animals" to "false",
            "spawn-monsters" to "false",
            "spawn-npcs" to "false",
        ) + config.properties.extraProperties
        val content = properties.entries.joinToString(System.lineSeparator()) { (key, value) -> "$key=$value" }
        Files.writeString(directory.resolve("server.properties"), content, StandardCharsets.UTF_8)
        val eula = "eula=true${System.lineSeparator()}"
        Files.writeString(directory.resolve("eula.txt"), eula, StandardCharsets.UTF_8)
    }
}
