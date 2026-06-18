package lol.simeon.testify.protocol.registry

import lol.simeon.testify.core.model.MinecraftVersion

public data class PlayPackets(
    public val acceptTeleportationServerbound: Int,
    public val chatMessageServerbound: Int,
    public val chatCommandServerbound: Int,
    public val interactServerbound: Int,
    public val playerCommandServerbound: Int,
    public val playerActionServerbound: Int,
    public val playerPositionServerbound: Int,
    public val playerRotationServerbound: Int,
    public val playerPositionRotationServerbound: Int,
    public val playerLoadedServerbound: Int,
    public val setHeldItemServerbound: Int,
    public val useItemOnServerbound: Int,
    public val useItemServerbound: Int,
    public val keepAliveServerbound: Int,
    public val pongServerbound: Int,
    public val disconnectClientbound: Int,
    public val disguisedChatClientbound: Int,
    public val keepAliveClientbound: Int,
    public val loginClientbound: Int,
    public val pingClientbound: Int,
    public val playerChatClientbound: Int,
    public val playerInfoUpdateClientbound: Int,
    public val playerPositionClientbound: Int,
    public val systemChatClientbound: Int,
) {
    public companion object {
        public fun forVersion(version: MinecraftVersion): PlayPackets =
            when (version) {
                MinecraftVersion.V1_21_11,
                MinecraftVersion.V26_1_2,
                -> PlayPackets(
                    acceptTeleportationServerbound = 0x00,
                    chatMessageServerbound = 0x08,
                    chatCommandServerbound = 0x06,
                    interactServerbound = 0x19,
                    playerCommandServerbound = 0x29,
                    playerActionServerbound = 0x2A,
                    playerPositionServerbound = 0x1D,
                    playerRotationServerbound = 0x1F,
                    playerPositionRotationServerbound = 0x1E,
                    playerLoadedServerbound = 0x2B,
                    setHeldItemServerbound = 0x34,
                    useItemOnServerbound = 0x3F,
                    useItemServerbound = 0x40,
                    keepAliveServerbound = 0x1B,
                    pongServerbound = 0x2C,
                    disconnectClientbound = 0x20,
                    disguisedChatClientbound = 0x21,
                    keepAliveClientbound = 0x2B,
                    loginClientbound = 0x30,
                    pingClientbound = 0x3B,
                    playerChatClientbound = 0x3F,
                    playerInfoUpdateClientbound = 0x44,
                    playerPositionClientbound = 0x46,
                    systemChatClientbound = 0x77,
                )
            }
    }
}
