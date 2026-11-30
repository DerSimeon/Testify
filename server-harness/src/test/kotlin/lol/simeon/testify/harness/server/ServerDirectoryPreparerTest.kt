package lol.simeon.testify.harness.server

import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.exists
import kotlin.io.path.readText
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import lol.simeon.testify.harness.config.ManagedServerConfig
import lol.simeon.testify.harness.config.ServerArtifactsConfig
import lol.simeon.testify.harness.config.ServerPropertiesConfig
import org.junit.jupiter.api.io.TempDir

class ServerDirectoryPreparerTest {
    @TempDir
    lateinit var directory: Path

    @Test
    fun `restart keeps plugin data and replaces jars`() {
        val work = directory.resolve("server")
        val first = jar("first.jar", "v1")
        val second = jar("second.jar", "v2")
        ServerDirectoryPreparer().prepare(config(work, listOf(first, second)), PORT)
        val dataFile = work.resolve("plugins/Example/config.yml")
        dataFile.parent.createDirectories()
        dataFile.writeText("kept")
        val marker = work.resolve("plugins/TestifyHelper/helper.properties")
        marker.parent.createDirectories()
        marker.writeText("port=1")
        first.writeText("v1-updated")

        ServerDirectoryPreparer().prepare(config(work, listOf(first)), PORT)

        assertEquals("kept", dataFile.readText())
        assertEquals("v1-updated", work.resolve("plugins/first.jar").readText())
        assertFalse(work.resolve("plugins/second.jar").exists())
        assertFalse(marker.exists())
        assertTrue(marker.parent.exists())
    }

    @Test
    fun `wipe option deletes plugin data`() {
        val work = directory.resolve("server")
        val plugin = jar("plugin.jar", "v1")
        val dataFile = work.resolve("plugins/Example/config.yml")
        dataFile.parent.createDirectories()
        dataFile.writeText("gone")

        ServerDirectoryPreparer().prepare(config(work, listOf(plugin), wipePluginData = true), PORT)

        assertFalse(dataFile.parent.exists())
        assertTrue(work.resolve("plugins/plugin.jar").exists())
    }

    private fun jar(name: String, content: String): Path =
        directory.resolve("source").createDirectories().resolve(name).also { it.writeText(content) }

    private fun config(work: Path, plugins: List<Path>, wipePluginData: Boolean = false): ManagedServerConfig =
        ManagedServerConfig(
            artifacts = ServerArtifactsConfig(workDirectory = work, wipePluginData = wipePluginData),
            plugins = plugins,
            properties = ServerPropertiesConfig(eulaAccepted = true),
        )

    private companion object {
        private const val PORT = 25565
    }
}
