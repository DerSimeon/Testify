package lol.simeon.testify.harness.config

import lol.simeon.testify.core.model.MinecraftVersion
import lol.simeon.testify.core.model.ServerAddress
import lol.simeon.testify.harness.platform.TestifyPlatform

public data class ExternalServerConfig(
    public val address: ServerAddress,
    public val version: MinecraftVersion,
    public val platform: TestifyPlatform = TestifyPlatform.EXTERNAL,
) {
    init {
        require(platform == TestifyPlatform.EXTERNAL) {
            "External server config must use EXTERNAL platform."
        }
    }
}
