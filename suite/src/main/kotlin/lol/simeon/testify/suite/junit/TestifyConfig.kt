package lol.simeon.testify.suite.junit

import lol.simeon.testify.core.model.MinecraftVersion
import lol.simeon.testify.core.model.ServerAddress

public data class TestifyConfig(
    public val address: ServerAddress = ServerAddress("localhost"),
    public val version: MinecraftVersion = MinecraftVersion.V1_21_11,
    public val botNamePrefix: String = "Testify",
) {
    init {
        require(botNamePrefix.isNotBlank()) { "Bot name prefix cannot be blank." }
    }
}
