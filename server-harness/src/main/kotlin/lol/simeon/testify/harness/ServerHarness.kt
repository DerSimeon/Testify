package lol.simeon.testify.harness

import java.nio.file.Path
import lol.simeon.testify.harness.artifact.DefaultServerArtifactResolver
import lol.simeon.testify.harness.artifact.ServerArtifactResolver
import lol.simeon.testify.harness.artifact.TestArtifacts
import lol.simeon.testify.harness.config.ExternalServerConfig
import lol.simeon.testify.harness.config.ManagedServerConfig
import lol.simeon.testify.harness.server.ExternalManagedServer
import lol.simeon.testify.harness.server.ManagedServer
import lol.simeon.testify.harness.server.ProcessManagedServer

/**
 * Starts managed servers or wraps external servers for Testify tests.
 */
public class ServerHarness(
    private val artifactResolver: ServerArtifactResolver = DefaultServerArtifactResolver(),
) {
    /** Resolves artifacts, prepares a working directory, and starts a managed server process. */
    public fun startManaged(config: ManagedServerConfig): ManagedServer =
        ProcessManagedServer(config, artifactResolver).also { it.start() }

    /** Creates a harness wrapper around an already-running server. */
    public fun external(
        config: ExternalServerConfig,
        artifactRoot: Path = Path.of("build", "testify-artifacts"),
    ): ManagedServer =
        ExternalManagedServer(config, TestArtifacts(artifactRoot)).also { it.start() }
}
