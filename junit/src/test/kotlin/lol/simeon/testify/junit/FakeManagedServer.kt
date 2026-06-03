package lol.simeon.testify.junit

import java.nio.file.Path
import lol.simeon.testify.core.model.MinecraftVersion
import lol.simeon.testify.core.model.ServerAddress
import lol.simeon.testify.harness.artifact.TestArtifacts
import lol.simeon.testify.harness.console.ServerConsole
import lol.simeon.testify.harness.platform.TestifyPlatform
import lol.simeon.testify.harness.server.ManagedServer

class FakeManagedServer(
    artifactRoot: Path,
    override val console: ServerConsole = FakeServerConsole(),
    override val workDirectory: Path? = null,
) : ManagedServer {
    override val address: ServerAddress = ServerAddress("127.0.0.1", 25565)
    override val platform: TestifyPlatform = TestifyPlatform.PAPER
    override val version: MinecraftVersion = MinecraftVersion.V1_21_11
    override val artifacts: TestArtifacts = TestArtifacts(artifactRoot)
    var started: Boolean = false
        private set
    var stopped: Boolean = false
        private set

    override fun start() {
        started = true
    }

    override fun stop() {
        stopped = true
    }
}
