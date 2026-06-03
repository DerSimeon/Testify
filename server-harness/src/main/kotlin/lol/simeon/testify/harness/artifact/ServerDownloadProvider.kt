package lol.simeon.testify.harness.artifact

import lol.simeon.testify.harness.config.ManagedServerConfig

internal interface ServerDownloadProvider {
    fun resolve(config: ManagedServerConfig): ResolvedServerArtifact
}
