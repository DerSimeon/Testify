package lol.simeon.testify.harness.artifact

import lol.simeon.testify.harness.config.ManagedServerConfig

internal class PurpurDownloadProvider : ServerDownloadProvider {
    override fun resolve(config: ManagedServerConfig): ResolvedServerArtifact {
        val build = config.artifacts.download.build
        val path = if (config.artifacts.download.latestBuildRequested) {
            "/v2/purpur/${config.version.id}/latest/download"
        } else {
            "/v2/purpur/${config.version.id}/$build/download"
        }
        val downloadUri = config.artifacts.download.purpurBaseUrl.resolve(path)
        return ResolvedServerArtifact(
            downloadUri = downloadUri,
            cacheFileName = "purpur-${config.version.id}-$build.jar",
        )
    }
}
