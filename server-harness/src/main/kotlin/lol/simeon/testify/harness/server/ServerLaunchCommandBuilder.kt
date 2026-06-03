package lol.simeon.testify.harness.server

import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import java.util.jar.Attributes
import java.util.jar.JarFile

internal object ServerLaunchCommandBuilder {
    fun build(
        javaExecutable: String,
        javaArguments: List<String>,
        serverJar: Path,
        serverArguments: List<String>,
        workDirectory: Path,
    ): List<String> {
        val jarCommand = jarCommand(serverJar, workDirectory)
        return listOf(javaExecutable) + javaArguments + jarCommand + serverArguments
    }

    private fun jarCommand(serverJar: Path, workDirectory: Path): List<String> {
        val mainClass = mainClass(serverJar)
        if (mainClass != null && mainClass in CLASSPATH_MAIN_CLASSES) {
            val librariesDirectory = findLibrariesDirectory(serverJar)
            if (librariesDirectory != null) {
                val argFile = writeClasspathArgFile(serverJar, librariesDirectory, mainClass, workDirectory)
                return listOf("@${argFile.toAbsolutePath()}")
            }
        }
        return listOf("-jar", serverJar.toAbsolutePath().toString())
    }

    private fun mainClass(serverJar: Path): String? =
        JarFile(serverJar.toFile()).use { jar ->
            jar.manifest?.mainAttributes?.getValue(Attributes.Name.MAIN_CLASS)
        }

    private fun findLibrariesDirectory(serverJar: Path): Path? =
        generateSequence(serverJar.toAbsolutePath().parent) { path -> path.parent }
            .map { path -> path.resolve("libraries") }
            .firstOrNull { path -> Files.isDirectory(path) }

    private fun writeClasspathArgFile(
        serverJar: Path,
        librariesDirectory: Path,
        mainClass: String,
        workDirectory: Path,
    ): Path {
        val classpath = buildClasspath(serverJar, librariesDirectory)
            .joinToString(separator = File.pathSeparator) { path -> path.toJavaArgumentPath() }
        val argFile = workDirectory.resolve(ARG_FILE_NAME)
        Files.writeString(
            argFile,
            listOf("-cp", quoteArgFileValue(classpath), mainClass).joinToString(separator = System.lineSeparator()),
        )
        return argFile
    }

    private fun buildClasspath(serverJar: Path, librariesDirectory: Path): List<Path> =
        listOf(serverJar.toAbsolutePath()) +
            Files.walk(librariesDirectory).use { paths ->
                paths.filter { path -> Files.isRegularFile(path) && path.fileName.toString().endsWith(".jar") }
                    .sorted()
                    .map { path -> path.toAbsolutePath() }
                    .toList()
            }

    private fun Path.toJavaArgumentPath(): String =
        normalize().toString().replace(File.separatorChar, '/')

    private fun quoteArgFileValue(value: String): String =
        "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\""

    private const val ARG_FILE_NAME = "testify-server-classpath.args"
    private val CLASSPATH_MAIN_CLASSES = setOf(
        "org.bukkit.craftbukkit.Main",
        "net.minecraft.server.Main",
    )
}
