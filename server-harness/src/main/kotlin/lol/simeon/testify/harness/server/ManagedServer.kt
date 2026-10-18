package lol.simeon.testify.harness.server

import java.nio.file.Path
import lol.simeon.testify.core.model.MinecraftVersion
import lol.simeon.testify.core.model.ServerAddress
import lol.simeon.testify.harness.artifact.TestArtifacts
import lol.simeon.testify.harness.console.ServerConsole
import lol.simeon.testify.harness.platform.TestifyPlatform

/**
 * Runtime handle for a Minecraft server used by a test.
 */
public interface ManagedServer : AutoCloseable {
    /** Address bots should connect to. */
    public val address: ServerAddress

    /** Platform family such as Paper, Purpur, Folia, or Velocity. */
    public val platform: TestifyPlatform

    /** Minecraft protocol version for the server. */
    public val version: MinecraftVersion

    /** Working directory for managed servers, or null for external servers. */
    public val workDirectory: Path?

    /** Artifact sink for this server run. */
    public val artifacts: TestArtifacts

    /** Console abstraction for commands and logs. */
    public val console: ServerConsole

    /**
     * Starts the server if it is not already running.
     *
     * Restarting on the same work directory keeps the world and plugin data folders. Plugin jars are
     * replaced with the configured ones, and `server.properties` is regenerated from the config.
     */
    public fun start(): Unit

    /** Stops the server and flushes artifacts. The work directory stays in place for a later [start]. */
    public fun stop(): Unit

    public override fun close(): Unit {
        stop()
    }
}
