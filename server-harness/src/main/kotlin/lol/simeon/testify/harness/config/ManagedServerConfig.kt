package lol.simeon.testify.harness.config

import java.nio.file.Path
import lol.simeon.testify.core.model.MinecraftVersion
import lol.simeon.testify.harness.platform.TestifyPlatform

public data class ManagedServerConfig(
    public val platform: TestifyPlatform = TestifyPlatform.PAPER,
    public val version: MinecraftVersion = MinecraftVersion.V1_21_11,
    public val network: ServerNetworkConfig = ServerNetworkConfig(),
    public val artifacts: ServerArtifactsConfig = ServerArtifactsConfig(),
    public val plugins: List<Path> = emptyList(),
    public val launch: ServerLaunchConfig = ServerLaunchConfig(),
    public val properties: ServerPropertiesConfig = ServerPropertiesConfig(),
    public val helperPluginEnabled: Boolean = true,
) {
    init {
        require(platform != TestifyPlatform.EXTERNAL) {
            "Managed server config cannot use EXTERNAL platform."
        }
    }
}
