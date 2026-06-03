package lol.simeon.testify.protocol.registry

public object LoginPackets {
    public const val LOGIN_START_SERVERBOUND: Int = 0x00
    public const val LOGIN_PLUGIN_RESPONSE_SERVERBOUND: Int = 0x02
    public const val LOGIN_ACKNOWLEDGED_SERVERBOUND: Int = 0x03
    public const val DISCONNECT_CLIENTBOUND: Int = 0x00
    public const val ENCRYPTION_REQUEST_CLIENTBOUND: Int = 0x01
    public const val LOGIN_SUCCESS_CLIENTBOUND: Int = 0x02
    public const val SET_COMPRESSION_CLIENTBOUND: Int = 0x03
    public const val LOGIN_PLUGIN_REQUEST_CLIENTBOUND: Int = 0x04
}
