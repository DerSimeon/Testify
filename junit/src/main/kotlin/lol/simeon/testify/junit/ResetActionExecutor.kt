package lol.simeon.testify.junit

import java.nio.file.Files
import java.nio.file.Path
import java.util.Properties
import lol.simeon.testify.harness.server.ManagedServer

internal object ResetActionExecutor {
    fun apply(actions: List<ResetAction>, server: ManagedServer) {
        if (actions.isEmpty()) {
            return
        }
        val workDirectory = server.workDirectory?.toAbsolutePath()?.normalize()
        if (workDirectory == null) {
            server.artifacts.append(RESET_ACTIONS_ARTIFACT, "skipped=no-managed-work-directory")
            return
        }
        actions.forEach { action ->
            when (action) {
                ResetAction.DELETE_WORLD -> deleteWorld(workDirectory, server, action)
                ResetAction.DELETE_PLAYER_DATA -> deletePlayerData(workDirectory, server, action)
            }
        }
    }

    private fun deleteWorld(workDirectory: Path, server: ManagedServer, action: ResetAction) {
        val levelName = levelName(workDirectory)
        listOf(levelName, "${levelName}_nether", "${levelName}_the_end").forEach { relative ->
            deleteRecursively(safeResolve(workDirectory, relative), server, action)
        }
    }

    private fun deletePlayerData(workDirectory: Path, server: ManagedServer, action: ResetAction) {
        val world = safeResolve(workDirectory, levelName(workDirectory))
        listOf("playerdata", "advancements", "stats").forEach { relative ->
            deleteRecursively(safeResolve(world, relative, boundary = workDirectory), server, action)
        }
        deleteRecursively(safeResolve(workDirectory, "usercache.json"), server, action)
    }

    private fun levelName(workDirectory: Path): String {
        val propertiesPath = workDirectory.resolve("server.properties")
        if (Files.notExists(propertiesPath)) {
            return DEFAULT_LEVEL_NAME
        }
        val properties = Properties()
        Files.newInputStream(propertiesPath).use(properties::load)
        return properties.getProperty("level-name")
            ?.takeIf(String::isNotBlank)
            ?: DEFAULT_LEVEL_NAME
    }

    private fun safeResolve(root: Path, relative: String): Path =
        safeResolve(root, relative, boundary = root)

    private fun safeResolve(base: Path, relative: String, boundary: Path): Path {
        val normalizedRoot = boundary.toAbsolutePath().normalize()
        val resolved = base.resolve(relative).toAbsolutePath().normalize()
        require(resolved.startsWith(normalizedRoot)) {
            "Reset action target escapes the managed server work directory: $relative"
        }
        return resolved
    }

    private fun deleteRecursively(path: Path, server: ManagedServer, action: ResetAction) {
        if (Files.notExists(path)) {
            server.artifacts.append(RESET_ACTIONS_ARTIFACT, "action=$action skipped=${path.toAbsolutePath()}")
            return
        }
        if (Files.isDirectory(path)) {
            Files.walk(path).use { paths ->
                paths.sorted(Comparator.reverseOrder())
                    .forEach(Files::deleteIfExists)
            }
        } else {
            Files.deleteIfExists(path)
        }
        server.artifacts.append(RESET_ACTIONS_ARTIFACT, "action=$action deleted=${path.toAbsolutePath()}")
    }

    private const val DEFAULT_LEVEL_NAME = "world"
    private const val RESET_ACTIONS_ARTIFACT = "reset-actions.txt"
}
