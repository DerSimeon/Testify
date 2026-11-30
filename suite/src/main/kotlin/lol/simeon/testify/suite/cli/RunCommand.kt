package lol.simeon.testify.suite.cli

import java.io.File
import java.util.concurrent.Callable
import lol.simeon.testify.core.model.MinecraftVersion
import lol.simeon.testify.core.model.ServerAddress
import lol.simeon.testify.harness.ServerHarness
import lol.simeon.testify.harness.config.ManagedServerConfig
import lol.simeon.testify.harness.config.ServerArtifactsConfig
import lol.simeon.testify.harness.config.ServerDownloadConfig
import lol.simeon.testify.harness.config.ServerLaunchConfig
import lol.simeon.testify.harness.config.ServerNetworkConfig
import lol.simeon.testify.harness.config.ServerPropertiesConfig
import lol.simeon.testify.harness.lifecycle.ServerLifecycle
import lol.simeon.testify.harness.platform.TestifyPlatform
import lol.simeon.testify.suite.discovery.SuiteLoader
import lol.simeon.testify.suite.runner.SuiteRunner
import picocli.CommandLine.Command
import picocli.CommandLine.Option

@Command(name = "run", mixinStandardHelpOptions = true, description = ["Run Testify suites."])
public class RunCommand : Callable<Int> {
    @Option(names = ["--host"], defaultValue = "localhost")
    public lateinit var host: String

    @Option(names = ["--port"], defaultValue = "25565")
    public var port: Int = ServerAddress.DEFAULT_PORT

    @Option(names = ["--version"], required = true)
    public lateinit var version: String

    @Option(names = ["--bot-name-prefix"], defaultValue = "Testify")
    public lateinit var botNamePrefix: String

    @Option(names = ["--report-dir"], defaultValue = "build/testify-reports")
    public lateinit var reportDir: File

    @Option(names = ["--lifecycle"], defaultValue = "EXTERNAL")
    public lateinit var lifecycle: ServerLifecycle

    @Option(names = ["--platform"], defaultValue = "PAPER")
    public lateinit var platform: TestifyPlatform

    @Option(names = ["--server-jar"])
    public var serverJar: File? = null

    @Option(names = ["--download-server"], defaultValue = "true")
    public var downloadServer: Boolean = true

    @Option(names = ["--server-build"], defaultValue = ServerDownloadConfig.LATEST_BUILD)
    public lateinit var serverBuild: String

    @Option(names = ["--work-dir"])
    public var workDirectory: File? = null

    @Option(names = ["--wipe-plugin-data"], defaultValue = "false")
    public var wipePluginData: Boolean = false

    @Option(names = ["--accept-eula"], description = ["Accept https://aka.ms/MinecraftEULA for managed servers."])
    public var acceptEula: Boolean = false

    @Option(names = ["--min-ram"], defaultValue = ServerLaunchConfig.DEFAULT_MINIMUM_HEAP)
    public lateinit var minimumHeap: String

    @Option(names = ["--max-ram"], defaultValue = ServerLaunchConfig.DEFAULT_MAXIMUM_HEAP)
    public lateinit var maximumHeap: String

    @Option(names = ["--aikar-flags"], defaultValue = "true")
    public var aikarFlags: Boolean = true

    @Option(names = ["--java-arg"], split = ",")
    public var javaArguments: Array<String> = emptyArray()

    @Option(names = ["--plugin"], split = ",")
    public var plugins: Array<File> = emptyArray()

    @Option(names = ["--suite"], split = ",")
    public var suiteClasses: Array<String> = emptyArray()

    @Option(names = ["--classpath"], split = ",")
    public var classpath: Array<File> = emptyArray()

    public override fun call(): Int {
        val suites = SuiteLoader(classpath.toList()).load(suiteClasses.toList())
        if (suites.isEmpty()) {
            System.err.println("No suites were discovered. Pass --suite or register TestifySuite with ServiceLoader.")
            return NO_SUITES_EXIT_CODE
        }
        val parsedVersion = MinecraftVersion.parse(version)
        val reports = if (lifecycle == ServerLifecycle.MANAGED) {
            ServerHarness().startManaged(managedConfig(parsedVersion)).use { server ->
                val runner = runner(server.address, parsedVersion)
                suites.map(runner::run)
            }
        } else {
            suites.map(runner(ServerAddress(host, port), parsedVersion)::run)
        }
        return if (reports.all { it.passed }) SUCCESS_EXIT_CODE else FAILURE_EXIT_CODE
    }

    private fun managedConfig(parsedVersion: MinecraftVersion): ManagedServerConfig =
        ManagedServerConfig(
            platform = platform,
            version = parsedVersion,
            network = ServerNetworkConfig(host, port),
            artifacts = ServerArtifactsConfig(
                serverJar = serverJar?.toPath(),
                download = ServerDownloadConfig(enabled = downloadServer, build = serverBuild),
                artifactDirectory = reportDir.toPath(),
                workDirectory = workDirectory?.toPath(),
                wipePluginData = wipePluginData,
            ),
            plugins = plugins.map { it.toPath() },
            launch = ServerLaunchConfig(
                javaArguments = ServerLaunchConfig.defaultJavaArguments(
                    minimumHeap = minimumHeap,
                    maximumHeap = maximumHeap,
                    aikarFlags = aikarFlags,
                ) + javaArguments.toList(),
            ),
            properties = ServerPropertiesConfig(eulaAccepted = acceptEula),
        )

    private fun runner(address: ServerAddress, parsedVersion: MinecraftVersion): SuiteRunner =
        SuiteRunner(
            address = address,
            version = parsedVersion,
            botNamePrefix = botNamePrefix,
            reportDir = reportDir,
        )

    private companion object {
        private const val SUCCESS_EXIT_CODE = 0
        private const val FAILURE_EXIT_CODE = 1
        private const val NO_SUITES_EXIT_CODE = 2
    }
}
