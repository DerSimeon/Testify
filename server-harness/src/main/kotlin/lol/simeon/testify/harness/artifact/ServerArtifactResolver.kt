package lol.simeon.testify.harness.artifact

import java.nio.file.Path
import lol.simeon.testify.harness.config.ManagedServerConfig

public interface ServerArtifactResolver {
    public fun resolve(config: ManagedServerConfig): Path
}
