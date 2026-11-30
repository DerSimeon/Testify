package lol.simeon.testify.junit

import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.ConcurrentHashMap

/**
 * Deletes artifacts left by earlier test runs, once per artifact directory and JVM, so one run keeps all of its own.
 */
internal object StaleArtifacts {
    private val cleared = ConcurrentHashMap.newKeySet<Path>()
    private val names = setOf(
        "failure.txt",
        "reset-failure.txt",
        "reset-actions.txt",
        "startup-failure.txt",
        "server.log",
        "server-latest.log",
        "server-workdir.txt",
        "helper-events.jsonl",
    )
    private val earlierRunLog = Regex("server-latest-run\\d+\\.log")

    // ponytail: per JVM only; forks or parallel test tasks sharing a directory can clear each other's files.
    @Synchronized
    fun clearOnce(directory: Path) {
        if (!cleared.add(directory.toAbsolutePath().normalize()) || !Files.isDirectory(directory)) {
            return
        }
        Files.list(directory).use { paths -> paths.toList() }
            .filter { path ->
                val name = path.fileName.toString()
                name in names || earlierRunLog.matches(name)
            }
            .forEach(Files::deleteIfExists)
    }
}
