package lol.simeon.testify.harness.server

import java.io.BufferedReader
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.time.Instant
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import lol.simeon.testify.core.model.MinecraftVersion
import lol.simeon.testify.core.model.ServerAddress
import lol.simeon.testify.harness.artifact.ServerArtifactResolver
import lol.simeon.testify.harness.artifact.TestArtifacts
import lol.simeon.testify.harness.config.ManagedServerConfig
import lol.simeon.testify.harness.console.ProcessServerConsole
import lol.simeon.testify.harness.console.ServerConsole
import lol.simeon.testify.harness.logging.ServerLogBuffer
import lol.simeon.testify.harness.platform.TestifyPlatform

internal class ProcessManagedServer(
    private val config: ManagedServerConfig,
    private val artifactResolver: ServerArtifactResolver,
    private val directoryPreparer: ServerDirectoryPreparer = ServerDirectoryPreparer(),
) : ManagedServer {
    private val logs = ServerLogBuffer()
    private val processConsole = ProcessServerConsole(logs)

    @Volatile
    private var ready = CountDownLatch(1)
    private var process: Process? = null
    private var logReader: Thread? = null
    private var allocatedPort: Int = config.network.port
    private var launchCommand: List<String> = emptyList()
    private var runNumber: Int = 0
    private var prepared: Boolean = false
    private var runStartedAt: Instant = Instant.now()

    override val platform: TestifyPlatform = config.platform
    override val version: MinecraftVersion = config.version
    override val artifacts: TestArtifacts = TestArtifacts(config.artifacts.artifactDirectory)
    override var workDirectory: Path? = null
        private set
    override val console: ServerConsole = processConsole

    override val address: ServerAddress
        get() = ServerAddress(config.network.host, allocatedPort)

    override fun start() {
        check(process == null) { "Server has already been started." }
        runNumber++
        runStartedAt = Instant.now()
        logs.startRun()
        val runReady = CountDownLatch(1)
        ready = runReady
        allocatedPort = config.network.port.takeIf { it != 0 } ?: PortAllocator.allocate()
        val jar = artifactResolver.resolve(config)
        val directory = directoryPreparer.prepare(config, allocatedPort, firstStart = !prepared)
        prepared = true
        workDirectory = directory
        launchCommand = ServerLaunchCommandBuilder.build(
            javaExecutable = config.launch.javaExecutable,
            javaArguments = config.launch.javaArguments,
            serverJar = jar,
            serverArguments = config.launch.serverArguments,
            workDirectory = directory,
        )
        writeStartupMetadata(directory)
        val startedProcess = ProcessBuilder(launchCommand)
            .directory(directory.toFile())
            .redirectErrorStream(true)
            .start()
        process = startedProcess
        processConsole.attach(startedProcess.outputStream.bufferedWriter(StandardCharsets.UTF_8))
        logReader = startLogReader(startedProcess.inputStream.bufferedReader(StandardCharsets.UTF_8), runReady)
        awaitReady()
    }

    override fun stop() {
        val activeProcess = process ?: return
        runCatching { processConsole.send("stop") }
        if (!activeProcess.waitFor(config.launch.shutdownTimeout.toMillis(), TimeUnit.MILLISECONDS)) {
            activeProcess.destroy()
            activeProcess.waitFor(1, TimeUnit.SECONDS)
        }
        processConsole.detach()
        logReader?.join(LOG_DRAIN_MILLIS)
        logReader = null
        process = null
        writeLogs()
    }

    private fun startLogReader(reader: BufferedReader, runReady: CountDownLatch): Thread =
        thread(start = true, isDaemon = true, name = "testify-server-log-${platform.name.lowercase()}") {
            reader.useLines { lines ->
                lines.forEach { line ->
                    logs.append(line)
                    if (config.launch.readinessPattern.containsMatchIn(line)) {
                        runReady.countDown()
                    }
                }
            }
        }

    private fun awaitReady() {
        val deadline = System.nanoTime() + config.launch.startupTimeout.toNanos()
        while (System.nanoTime() < deadline) {
            if (ready.await(READINESS_POLL_MILLIS, TimeUnit.MILLISECONDS)) {
                return
            }
            val activeProcess = process
            if (activeProcess != null && !activeProcess.isAlive) {
                stop()
                writeStartupFailureArtifacts()
                error(startupExitMessage(activeProcess.exitValue()))
            }
        }
        stop()
        writeStartupFailureArtifacts()
        error(startupTimeoutMessage())
    }

    /**
     * Appends this run's output to `server.log` under a `--- run N started <timestamp> ---` marker and copies the
     * server's `logs/latest.log` to `server-latest.log`, first renaming the previous run's copy to
     * `server-latest-run<N-1>.log`.
     */
    private fun writeLogs() {
        artifacts.append("server.log", "--- run $runNumber started $runStartedAt ---")
        logs.currentRunLines().forEach { line -> artifacts.append("server.log", line) }
        val latest = artifacts.path("server-latest.log")
        if (runNumber > 1 && Files.isRegularFile(latest)) {
            val previous = artifacts.path("server-latest-run${runNumber - 1}.log")
            Files.move(latest, previous, StandardCopyOption.REPLACE_EXISTING)
        }
        copyServerFileLog("logs/latest.log", "server-latest.log")
    }

    private fun writeStartupMetadata(directory: Path) {
        artifacts.append("server-workdir.txt", "workDirectory=${directory.toAbsolutePath()}")
        artifacts.append("server-workdir.txt", "address=${address}")
        artifacts.append("server-workdir.txt", "command=${launchCommand.joinToString(separator = " ")}")
    }

    private fun writeStartupFailureArtifacts() {
        artifacts.append("startup-failure.txt", "Server did not become ready within ${config.launch.startupTimeout}.")
        artifacts.append("startup-failure.txt", "Work directory: ${workDirectory?.toAbsolutePath()}")
        artifacts.append("startup-failure.txt", "Artifact directory: ${artifacts.root.toAbsolutePath()}")
        val recent = recentLogLines()
        if (recent.isEmpty()) {
            artifacts.append("startup-failure.txt", "No stdout/stderr lines were captured before readiness timed out.")
        } else {
            artifacts.append("startup-failure.txt", "Recent stdout/stderr:")
            recent.forEach { line -> artifacts.append("startup-failure.txt", line) }
        }
    }

    private fun startupTimeoutMessage(): String {
        val recent = recentLogLines()
        val logSummary = if (recent.isEmpty()) {
            "No stdout/stderr lines were captured. Check server-latest.log or the work directory."
        } else {
            recent.joinToString(separator = System.lineSeparator())
        }
        return "Server did not become ready within ${config.launch.startupTimeout}. " +
            "Artifacts: ${artifacts.root.toAbsolutePath()}. Work directory: ${workDirectory?.toAbsolutePath()}." +
            System.lineSeparator() + "Recent server output:" + System.lineSeparator() + logSummary
    }

    private fun startupExitMessage(exitCode: Int): String =
        "Server process exited with code $exitCode before becoming ready. " +
            "Artifacts: ${artifacts.root.toAbsolutePath()}. Work directory: ${workDirectory?.toAbsolutePath()}." +
            System.lineSeparator() + "Recent server output:" + System.lineSeparator() +
            recentLogLines().joinToString(separator = System.lineSeparator()).ifBlank {
                "No stdout/stderr lines were captured."
            }

    private fun recentLogLines(): List<String> = logs.currentRunLines().takeLast(RECENT_LOG_LINES)

    private fun copyServerFileLog(source: String, target: String) {
        val directory = workDirectory ?: return
        val sourcePath = directory.resolve(source)
        if (Files.isRegularFile(sourcePath)) {
            Files.copy(sourcePath, artifacts.path(target), StandardCopyOption.REPLACE_EXISTING)
        }
    }

    private companion object {
        private const val RECENT_LOG_LINES = 25
        private const val READINESS_POLL_MILLIS = 100L
        private const val LOG_DRAIN_MILLIS = 1_000L
    }
}
