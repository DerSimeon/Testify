package lol.simeon.testify.harness.config

import java.net.URI
import java.nio.file.Path

/**
 * Artifact source, cache, and output directories for a managed server run.
 */
public data class ServerArtifactsConfig(
    public val serverJar: Path? = null,
    public val downloadUrl: URI? = null,
    public val download: ServerDownloadConfig = ServerDownloadConfig(),
    public val cacheDirectory: Path = Path.of("build", "testify-cache"),
    public val artifactDirectory: Path = Path.of("build", "testify-artifacts"),
    public val workDirectory: Path? = null,
    /** Deletes the whole `plugins` directory, including plugin data folders, on every start. */
    public val wipePluginData: Boolean = false,
)
