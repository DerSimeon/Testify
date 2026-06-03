package lol.simeon.testify.harness.server

import java.nio.file.Path
import lol.simeon.testify.core.model.MinecraftVersion
import lol.simeon.testify.core.model.ServerAddress
import lol.simeon.testify.harness.artifact.TestArtifacts
import lol.simeon.testify.harness.config.ExternalServerConfig
import lol.simeon.testify.harness.console.ExternalServerConsole
import lol.simeon.testify.harness.console.ServerConsole
import lol.simeon.testify.harness.platform.TestifyPlatform

internal class ExternalManagedServer(
    private val config: ExternalServerConfig,
    override val artifacts: TestArtifacts,
) : ManagedServer {
    override val address: ServerAddress = config.address
    override val platform: TestifyPlatform = config.platform
    override val version: MinecraftVersion = config.version
    override val workDirectory: Path? = null
    override val console: ServerConsole = ExternalServerConsole()

    override fun start(): Unit = Unit

    override fun stop(): Unit = Unit
}
