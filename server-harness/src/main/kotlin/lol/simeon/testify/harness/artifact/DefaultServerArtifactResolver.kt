package lol.simeon.testify.harness.artifact

import java.nio.file.Files
import java.nio.file.Path
import lol.simeon.testify.core.annotation.TestifyPreview
import lol.simeon.testify.harness.config.ManagedServerConfig
import lol.simeon.testify.harness.platform.TestifyPlatform

@OptIn(TestifyPreview::class)
internal class DefaultServerArtifactResolver(
    private val httpClient: ServerArtifactHttpClient = ServerArtifactHttpClient(),
    private val paperFill: ServerDownloadProvider = PaperFillDownloadProvider(httpClient),
    private val purpur: ServerDownloadProvider = PurpurDownloadProvider(),
) : ServerArtifactResolver {
    override fun resolve(config: ManagedServerConfig): Path {
        config.artifacts.serverJar?.let { jar ->
            require(Files.isRegularFile(jar)) { "Configured server jar does not exist: $jar" }
            return jar
        }
        Files.createDirectories(config.artifacts.cacheDirectory)
        val artifact = config.artifacts.downloadUrl?.let { direct ->
            ResolvedServerArtifact(direct, "${config.platform.name.lowercase()}-${config.version.id}.jar")
        } ?: resolveDownload(config)
        val target = config.artifacts.cacheDirectory.resolve(artifact.cacheFileName)
        if (Files.notExists(target)) {
            httpClient.download(artifact.downloadUri, target, config.artifacts.download.userAgent)
        }
        return target
    }

    private fun resolveDownload(config: ManagedServerConfig): ResolvedServerArtifact {
        check(config.artifacts.download.enabled) {
            "No server artifact source configured for ${config.platform} ${config.version.id}. " +
                "Set serverJar, downloadUrl, or enable platform downloads."
        }
        return when (config.platform) {
            TestifyPlatform.PAPER,
            TestifyPlatform.FOLIA,
            TestifyPlatform.VELOCITY,
            -> paperFill.resolve(config)
            TestifyPlatform.PURPUR -> purpur.resolve(config)
            TestifyPlatform.SPIGOT -> error(
                "Automatic Spigot downloads are unsupported. Configure serverJar or downloadUrl.",
            )
            TestifyPlatform.EXTERNAL -> error("External servers do not resolve managed server artifacts.")
        }
    }
}
