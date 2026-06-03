package lol.simeon.testify.protocol.transport

import lol.simeon.testify.protocol.codec.PacketReader

public data class PacketFrame(
    public val id: Int,
    public val data: ByteArray,
) {
    public fun reader(): PacketReader = PacketReader(data)
}
