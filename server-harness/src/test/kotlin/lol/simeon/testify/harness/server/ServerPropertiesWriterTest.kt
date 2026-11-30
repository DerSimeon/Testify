package lol.simeon.testify.harness.server

import java.nio.file.Path
import kotlin.io.path.exists
import kotlin.io.path.readText
import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import lol.simeon.testify.harness.config.ManagedServerConfig
import lol.simeon.testify.harness.config.ServerNetworkConfig
import lol.simeon.testify.harness.config.ServerPropertiesConfig
import org.junit.jupiter.api.io.TempDir

class ServerPropertiesWriterTest {
    @TempDir
    lateinit var directory: Path

    @Test
    fun `writes offline server properties and accepted eula`() {
        val config = ManagedServerConfig(
            network = ServerNetworkConfig("127.0.0.1", 25565),
            properties = ServerPropertiesConfig(
                eulaAccepted = true,
                extraProperties = mapOf("difficulty" to "peaceful"),
            ),
        )

        ServerPropertiesWriter.write(config, directory, 25565)

        val properties = directory.resolve("server.properties").readText()
        assertTrue(properties.contains("online-mode=false"))
        assertTrue(properties.contains("white-list=false"))
        assertTrue(properties.contains("server-port=25565"))
        assertTrue(properties.contains("view-distance=2"))
        assertTrue(properties.contains("simulation-distance=2"))
        assertTrue(properties.contains("spawn-monsters=false"))
        assertTrue(properties.contains("difficulty=peaceful"))
        assertTrue(directory.resolve("eula.txt").readText().contains("eula=true"))
    }

    @Test
    fun `refuses to start without an explicitly accepted eula`() {
        val failure = assertFailsWith<IllegalArgumentException> {
            ServerPropertiesWriter.write(ManagedServerConfig(), directory, 25565)
        }

        assertTrue(failure.message.orEmpty().contains("https://aka.ms/MinecraftEULA"))
        assertFalse(directory.resolve("eula.txt").exists())
    }
}
