package lol.simeon.testify.harness.server

import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import lol.simeon.testify.core.annotation.TestifyPreview
import lol.simeon.testify.harness.config.ManagedServerConfig
import lol.simeon.testify.harness.platform.TestifyPlatform

@OptIn(TestifyPreview::class)
internal class ServerDirectoryPreparer {
    fun prepare(config: ManagedServerConfig, port: Int): Path {
        val prefix = "testify-${config.platform.name.lowercase()}-"
        val directory = config.artifacts.workDirectory ?: Files.createTempDirectory(prefix)
        Files.createDirectories(directory)
        copyPlugins(config, directory)
        if (config.platform != TestifyPlatform.VELOCITY) {
            ServerPropertiesWriter.write(config, directory, port)
        }
        return directory
    }

    /**
     * Replaces the top-level plugin jars with the configured ones. Plugin data folders survive a restart
     * unless [lol.simeon.testify.harness.config.ServerArtifactsConfig.wipePluginData] is set.
     */
    private fun copyPlugins(config: ManagedServerConfig, directory: Path) {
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
        config.plugins.forEach { plugin ->
            require(Files.isRegularFile(plugin)) { "Plugin jar does not exist: $plugin" }
            Files.copy(plugin, pluginsDirectory.resolve(plugin.fileName), StandardCopyOption.REPLACE_EXISTING)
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
}
