package lol.simeon.testify.protocol.registry

public object StatusPackets {
    public const val HANDSHAKE_SERVERBOUND: Int = 0x00
    public const val STATUS_REQUEST_SERVERBOUND: Int = 0x00
    public const val PING_REQUEST_SERVERBOUND: Int = 0x01
    public const val STATUS_RESPONSE_CLIENTBOUND: Int = 0x00
    public const val PONG_RESPONSE_CLIENTBOUND: Int = 0x01
}
