package lol.simeon.testify.harness.artifact

import java.net.URI

internal data class ResolvedServerArtifact(
    val downloadUri: URI,
    val cacheFileName: String,
)
