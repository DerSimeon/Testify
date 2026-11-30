package lol.simeon.testify.harness.server

import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import lol.simeon.testify.core.annotation.TestifyPreview
import lol.simeon.testify.harness.config.ManagedServerConfig
import lol.simeon.testify.harness.platform.TestifyPlatform

@OptIn(TestifyPreview::class)
internal class ServerDirectoryPreparer {
    fun prepare(config: ManagedServerConfig, port: Int, firstStart: Boolean = true): Path {
        val fixtures = if (firstStart) config.artifacts.files else emptyList()
        fixtures.forEach { require(Files.isDirectory(it)) { "Fixture directory does not exist: $it" } }
        val prefix = "testify-${config.platform.name.lowercase()}-"
        val directory = config.artifacts.workDirectory ?: Files.createTempDirectory(prefix)
        val created = isMissingOrEmpty(directory)
        if (firstStart && config.artifacts.cleanStart && !created) {
            deleteServerState(directory)
        }
        Files.createDirectories(directory)
        if (created) {
            // Marks directories cleanStart may delete; never written into a directory that already had content.
            Files.writeString(directory.resolve(OWNED_MARKER), "")
        }
        copyPlugins(config, directory, fixtures)
        if (config.platform != TestifyPlatform.VELOCITY) {
            ServerPropertiesWriter.write(config, directory, port)
        }
        return directory
    }

    /**
     * Replaces the top-level plugin jars with the configured ones. Plugin data folders survive a restart
     * unless [lol.simeon.testify.harness.config.ServerArtifactsConfig.wipePluginData] is set.
     */
    private fun copyPlugins(config: ManagedServerConfig, directory: Path, fixtures: List<Path>) {
        val pluginsDirectory = directory.resolve("plugins")
        if (config.artifacts.wipePluginData) {
            deleteDirectory(pluginsDirectory)
        }
        Files.createDirectories(pluginsDirectory)
        Files.list(pluginsDirectory).use { paths ->
            paths.filter { Files.isRegularFile(it) && it.fileName.toString().endsWith(".jar") }
                .forEach(Files::delete)
        }
        // The helper plugin rewrites this marker on enable; a stale one would hand out the previous run's port.
        Files.deleteIfExists(pluginsDirectory.resolve("TestifyHelper").resolve("helper.properties"))
        fixtures.forEach { copyDirectory(it, directory) }
        config.plugins.forEach { plugin ->
            require(Files.isRegularFile(plugin)) { "Plugin jar does not exist: $plugin" }
            Files.copy(plugin, pluginsDirectory.resolve(plugin.fileName), StandardCopyOption.REPLACE_EXISTING)
        }
    }

    private fun isMissingOrEmpty(directory: Path): Boolean =
        Files.notExists(directory) || Files.list(directory).use { !it.findAny().isPresent }

    private fun deleteServerState(directory: Path) {
        val absolute = directory.toAbsolutePath().normalize()
        val testifyBuildDirectory = Path.of("build", "testify-server").toAbsolutePath()
        val owned = Files.exists(directory.resolve(OWNED_MARKER)) ||
            absolute != testifyBuildDirectory && absolute.startsWith(testifyBuildDirectory)
        require(owned) {
            "cleanStart will not delete $absolute because Testify did not create it. Delete it once by hand."
        }
        Files.list(directory).use { paths -> paths.toList() }
            .filterNot { it.fileName.toString() in KEPT_ON_CLEAN_START }
            .forEach(::deleteDirectory)
    }

    private fun copyDirectory(source: Path, target: Path) {
        Files.walk(source).use { paths ->
            paths.filter { Files.isRegularFile(it) }.forEach { file ->
                val destination = target.resolve(source.relativize(file))
                Files.createDirectories(destination.parent)
                Files.copy(file, destination, StandardCopyOption.REPLACE_EXISTING)
            }
        }
    }

    private fun deleteDirectory(directory: Path) {
        if (Files.notExists(directory)) {
            return
        }
        Files.walk(directory).use { paths ->
            paths.sorted(Comparator.reverseOrder())
                .forEach(Files::deleteIfExists)
        }
    }

    private companion object {
        private const val OWNED_MARKER = ".testify-server"
        private val KEPT_ON_CLEAN_START = setOf(OWNED_MARKER, "libraries", "cache", "versions")
    }
}
