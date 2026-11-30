package lol.simeon.testify.protocol.registry

import lol.simeon.testify.core.model.MinecraftVersion

public data class PlayPackets(
    public val acceptTeleportationServerbound: Int,
    public val chatMessageServerbound: Int,
    public val chatCommandServerbound: Int,
    public val commandSuggestionServerbound: Int,
    public val clientTickEndServerbound: Int,
    public val containerClickServerbound: Int,
    public val interactServerbound: Int,
    public val playerCommandServerbound: Int,
    public val playerInputServerbound: Int,
    public val playerActionServerbound: Int,
    public val playerPositionServerbound: Int,
    public val playerRotationServerbound: Int,
    public val playerPositionRotationServerbound: Int,
    public val playerLoadedServerbound: Int,
    public val setHeldItemServerbound: Int,
    /** Arm swing: `swing` (hand payload) before 26.3, the payload-less `punch` from 26.3. */
    public val swingServerbound: Int,
    public val useItemOnServerbound: Int,
    public val useItemServerbound: Int,
    public val commandSuggestionsClientbound: Int,
    public val containerSetContentClientbound: Int,
    public val containerSetSlotClientbound: Int,
    public val keepAliveServerbound: Int,
    public val pongServerbound: Int,
    public val disconnectClientbound: Int,
    public val disguisedChatClientbound: Int,
    public val keepAliveClientbound: Int,
    /** `level_chunk_with_light`: chunk x and z as ints, followed by the chunk data. */
    public val levelChunkClientbound: Int,
    public val loginClientbound: Int,
    public val openScreenClientbound: Int,
    public val pingClientbound: Int,
    public val playerChatClientbound: Int,
    public val playerInfoUpdateClientbound: Int,
    public val playerPositionClientbound: Int,
    public val respawnClientbound: Int,
    public val systemChatClientbound: Int,
    /** Dedicated `attack` packet from 26.1; null before, where attacks are an `interact` action. */
    public val attackServerbound: Int? = null,
) {
    public companion object {
        public fun forVersion(version: MinecraftVersion): PlayPackets =
            when (version) {
                MinecraftVersion.V1_21_11 -> V1_21_11
                MinecraftVersion.V26_1_1,
                MinecraftVersion.V26_1_2,
                MinecraftVersion.V26_2,
                -> V26_1
                MinecraftVersion.V26_3 -> V26_3
            }

        private val V1_21_11 = PlayPackets(
            acceptTeleportationServerbound = 0x00,
            chatMessageServerbound = 0x08,
            chatCommandServerbound = 0x06,
            commandSuggestionServerbound = 0x0E,
            clientTickEndServerbound = 0x0C,
            containerClickServerbound = 0x11,
            interactServerbound = 0x19,
            playerCommandServerbound = 0x29,
            playerInputServerbound = 0x2A,
            playerActionServerbound = 0x28,
            playerPositionServerbound = 0x1D,
            playerRotationServerbound = 0x1F,
            playerPositionRotationServerbound = 0x1E,
            playerLoadedServerbound = 0x2B,
            setHeldItemServerbound = 0x34,
            swingServerbound = 0x3C,
            useItemOnServerbound = 0x3F,
            useItemServerbound = 0x40,
            commandSuggestionsClientbound = 0x0F,
            containerSetContentClientbound = 0x12,
            containerSetSlotClientbound = 0x14,
            keepAliveServerbound = 0x1B,
            pongServerbound = 0x2C,
            disconnectClientbound = 0x20,
            disguisedChatClientbound = 0x21,
            keepAliveClientbound = 0x2B,
            levelChunkClientbound = 0x2C,
            loginClientbound = 0x30,
            openScreenClientbound = 0x39,
            pingClientbound = 0x3B,
            playerChatClientbound = 0x3F,
            playerInfoUpdateClientbound = 0x44,
            playerPositionClientbound = 0x46,
            respawnClientbound = 0x50,
            systemChatClientbound = 0x77,
        )

        /** Shared by 26.1.1, 26.1.2, and 26.2. */
        private val V26_1 = V1_21_11.copy(
            attackServerbound = 0x01,
            chatMessageServerbound = 0x09,
            chatCommandServerbound = 0x07,
            commandSuggestionServerbound = 0x0F,
            clientTickEndServerbound = 0x0D,
            containerClickServerbound = 0x12,
            interactServerbound = 0x1A,
            playerCommandServerbound = 0x2A,
            playerInputServerbound = 0x2B,
            playerActionServerbound = 0x29,
            playerPositionServerbound = 0x1E,
            playerRotationServerbound = 0x20,
            playerPositionRotationServerbound = 0x1F,
            playerLoadedServerbound = 0x2C,
            setHeldItemServerbound = 0x35,
            swingServerbound = 0x3F,
            useItemOnServerbound = 0x42,
            useItemServerbound = 0x43,
            keepAliveServerbound = 0x1C,
            pongServerbound = 0x2D,
            keepAliveClientbound = 0x2C,
            levelChunkClientbound = 0x2D,
            loginClientbound = 0x31,
            openScreenClientbound = 0x3B,
            pingClientbound = 0x3D,
            playerChatClientbound = 0x41,
            playerInfoUpdateClientbound = 0x46,
            playerPositionClientbound = 0x48,
            respawnClientbound = 0x52,
            systemChatClientbound = 0x79,
        )

        private val V26_3 = V26_1.copy(
            setHeldItemServerbound = 0x36,
            swingServerbound = 0x2E,
            keepAliveClientbound = 0x2D,
            levelChunkClientbound = 0x2E,
            loginClientbound = 0x32,
            openScreenClientbound = 0x3C,
            pingClientbound = 0x3E,
            playerChatClientbound = 0x42,
            playerInfoUpdateClientbound = 0x47,
            playerPositionClientbound = 0x49,
            respawnClientbound = 0x54,
            systemChatClientbound = 0x7C,
        )
    }
}
