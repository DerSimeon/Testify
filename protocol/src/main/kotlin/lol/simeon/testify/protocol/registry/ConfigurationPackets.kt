package lol.simeon.testify.protocol.registry

import lol.simeon.testify.core.model.MinecraftVersion

public object ConfigurationPackets {
    public const val CLIENT_INFORMATION_SERVERBOUND: Int = 0x00
    public const val CUSTOM_PAYLOAD_CLIENTBOUND: Int = 0x01
    public const val CUSTOM_PAYLOAD_SERVERBOUND: Int = 0x02
    public const val FINISH_CONFIGURATION_SERVERBOUND: Int = 0x03
    public const val DISCONNECT_CLIENTBOUND: Int = 0x02
    public const val FINISH_CONFIGURATION_CLIENTBOUND: Int = 0x03
    public const val KEEP_ALIVE_CLIENTBOUND: Int = 0x04
    public const val KEEP_ALIVE_SERVERBOUND: Int = 0x04
    public const val PING_CLIENTBOUND: Int = 0x05
    public const val PONG_SERVERBOUND: Int = 0x05
    public const val RESOURCE_PACK_SERVERBOUND: Int = 0x06
    public const val SELECT_KNOWN_PACKS_SERVERBOUND: Int = 0x07

    /** The only configuration packet whose id differs between supported versions. */
    public fun selectKnownPacksClientbound(version: MinecraftVersion): Int =
        if (version >= MinecraftVersion.V26_3) 0x0F else 0x0E
}
