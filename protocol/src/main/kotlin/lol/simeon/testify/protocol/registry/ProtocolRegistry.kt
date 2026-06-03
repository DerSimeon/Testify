package lol.simeon.testify.protocol.registry

import lol.simeon.testify.core.annotation.TestifyPreview
import lol.simeon.testify.core.model.MinecraftVersion

@TestifyPreview
public data class ProtocolRegistry(
    public val version: MinecraftVersion,
    public val status: StatusPackets = StatusPackets,
    public val login: LoginPackets = LoginPackets,
    public val configuration: ConfigurationPackets = ConfigurationPackets,
    public val play: PlayPackets = PlayPackets.forVersion(version),
) {
    public companion object {
        public fun forVersion(version: MinecraftVersion): ProtocolRegistry = ProtocolRegistry(version)
    }
}
