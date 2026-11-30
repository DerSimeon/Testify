package lol.simeon.testify.harness.server

import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.exists
import kotlin.io.path.readText
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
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

    @Test
    fun `clean start deletes server state on the first start but keeps downloads`() {
        val work = directory.resolve("server")
        val preparer = ServerDirectoryPreparer()
        val config = config(work, emptyList(), cleanStart = true)
        preparer.prepare(config, PORT)
        val world = file(work, "world/level.dat", "old")
        val data = file(work, "plugins/Example/data.yml", "old")
        val library = file(work, "libraries/lib.jar", "kept")

        preparer.prepare(config, PORT, firstStart = false)
        assertTrue(world.exists(), "restart must keep the world")

        preparer.prepare(config, PORT)

        assertFalse(world.exists())
        assertFalse(data.exists())
        assertTrue(library.exists())
    }

    @Test
    fun `clean start refuses a directory Testify did not create`() {
        val work = directory.resolve("precious")
        val precious = file(work, "notes.txt", "mine")
        val config = config(work, emptyList(), cleanStart = true)

        assertFailsWith<IllegalArgumentException> { ServerDirectoryPreparer().prepare(config, PORT) }
        // A first run without cleanStart must not claim the directory either.
        ServerDirectoryPreparer().prepare(config(work, emptyList()), PORT)
        assertFailsWith<IllegalArgumentException> { ServerDirectoryPreparer().prepare(config, PORT) }

        assertTrue(precious.exists())
    }

    @Test
    fun `fixture files are copied into the server directory on the first start`() {
        val fixtures = directory.resolve("fixtures")
        file(fixtures, "plugins/Example/config.yml", "seeded")
        val work = directory.resolve("server")
        val preparer = ServerDirectoryPreparer()
        val config = config(work, emptyList(), files = listOf(fixtures))
        val target = work.resolve("plugins/Example/config.yml")

        preparer.prepare(config, PORT)
        assertEquals("seeded", target.readText())
        target.writeText("changed by plugin")
        preparer.prepare(config, PORT, firstStart = false)

        assertEquals("changed by plugin", target.readText())
    }

    @Test
    fun `missing fixture directory fails with its path`() {
        val config = config(directory.resolve("server"), emptyList(), files = listOf(directory.resolve("nope")))

        val failure = assertFailsWith<IllegalArgumentException> { ServerDirectoryPreparer().prepare(config, PORT) }

        assertTrue("nope" in failure.message.orEmpty())
    }

    private fun file(root: Path, relative: String, content: String): Path =
        root.resolve(relative).also {
            it.parent.createDirectories()
            it.writeText(content)
        }

    private fun jar(name: String, content: String): Path =
        directory.resolve("source").createDirectories().resolve(name).also { it.writeText(content) }

    private fun config(
        work: Path,
        plugins: List<Path>,
        wipePluginData: Boolean = false,
        cleanStart: Boolean = false,
        files: List<Path> = emptyList(),
    ): ManagedServerConfig =
        ManagedServerConfig(
            artifacts = ServerArtifactsConfig(
                workDirectory = work,
                wipePluginData = wipePluginData,
                cleanStart = cleanStart,
                files = files,
            ),
            plugins = plugins,
            properties = ServerPropertiesConfig(eulaAccepted = true),
        )

    private companion object {
        private const val PORT = 25565
    }
}
