package lol.simeon.testify.junit

import java.nio.file.Files
import java.nio.file.Path
import java.time.Duration
import lol.simeon.testify.core.model.MinecraftVersion
import lol.simeon.testify.core.model.ServerAddress
import lol.simeon.testify.harness.config.ExternalServerConfig
import lol.simeon.testify.harness.config.ManagedServerConfig
import lol.simeon.testify.harness.config.ServerArtifactsConfig
import lol.simeon.testify.harness.config.ServerDownloadConfig
import lol.simeon.testify.harness.config.ServerLaunchConfig
import lol.simeon.testify.harness.config.ServerNetworkConfig
import lol.simeon.testify.harness.config.ServerPropertiesConfig
import lol.simeon.testify.harness.lifecycle.ServerLifecycle
import lol.simeon.testify.harness.platform.TestifyPlatform
import lol.simeon.testify.helper.session.HelperSession

/**
 * Server lifecycle and artifact settings used by the JUnit extension.
 */
public data class ServerFixtureConfig(
    public val lifecycle: ServerLifecycle = ServerLifecycle.MANAGED,
    public val platform: TestifyPlatform = TestifyPlatform.PAPER,
    public val version: MinecraftVersion = MinecraftVersion.V26_3,
    public val host: String = "127.0.0.1",
    public val port: Int = 0,
    public val plugins: List<Path> = emptyList(),
    public val serverJar: Path? = null,
    public val downloadServer: Boolean = true,
    public val serverBuild: String = ServerDownloadConfig.LATEST_BUILD,
    public val userAgent: String = ServerDownloadConfig.DEFAULT_USER_AGENT,
    public val artifactDirectory: Path = Path.of("build", "testify-artifacts"),
    public val workDirectory: Path? = null,
    public val wipePluginData: Boolean = false,
    public val runOnce: Boolean = false,
    public val minimumHeap: String = ServerLaunchConfig.DEFAULT_MINIMUM_HEAP,
    public val maximumHeap: String = ServerLaunchConfig.DEFAULT_MAXIMUM_HEAP,
    public val aikarFlags: Boolean = true,
    public val javaArguments: List<String> = emptyList(),
    public val resetActions: List<ResetAction> = emptyList(),
    public val serverProperties: Map<String, String> = emptyMap(),
    public val acceptEula: Boolean = false,
    public val startupTimeout: Duration = Duration.ofSeconds(60),
    public val javaExecutable: String = ServerLaunchConfig.currentJavaExecutable(),
    public val cleanStart: Boolean = false,
    public val files: List<Path> = emptyList(),
) {
    /**
     * Converts this fixture into a managed-server harness config.
     */
    public fun managed(helperPluginEnabled: Boolean): ManagedServerConfig =
        ManagedServerConfig(
            platform = platform,
            version = version,
            network = ServerNetworkConfig(host, port),
            artifacts = ServerArtifactsConfig(
                serverJar = serverJar,
                download = ServerDownloadConfig(
                    enabled = downloadServer,
                    build = serverBuild,
                    userAgent = userAgent,
                ),
                artifactDirectory = artifactDirectory,
                workDirectory = workDirectory,
                wipePluginData = wipePluginData,
                cleanStart = cleanStart,
                files = files,
            ),
            plugins = plugins + helperPluginJar(helperPluginEnabled),
            launch = ServerLaunchConfig(
                javaExecutable = javaExecutable,
                startupTimeout = startupTimeout,
                javaArguments = ServerLaunchConfig.defaultJavaArguments(
                    minimumHeap = minimumHeap,
                    maximumHeap = maximumHeap,
                    aikarFlags = aikarFlags,
                ) + javaArguments,
            ),
            properties = ServerPropertiesConfig(eulaAccepted = acceptEula, extraProperties = serverProperties),
            helperPluginEnabled = helperPluginEnabled,
        )

    /**
     * Converts this fixture into an external-server harness config.
     */
    public fun external(): ExternalServerConfig =
        ExternalServerConfig(
            address = ServerAddress(host, port.takeIf { it != 0 } ?: ServerAddress.DEFAULT_PORT),
            version = version,
        )

    private fun helperPluginJar(enabled: Boolean): List<Path> {
        if (!enabled) {
            return emptyList()
        }
        val location = HelperSession::class.java.protectionDomain.codeSource.location.toURI()
        val path = Path.of(location)
        require(Files.isRegularFile(path)) {
            "The Testify helper plugin is enabled, but no helper-plugin jar could be resolved from $path. " +
                "Use the published testify-junit artifact, run publishToMavenLocal before sample tests, " +
                "or set helperPlugin = false for pure protocol tests."
        }
        return listOf(path)
    }

}
