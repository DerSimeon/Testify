package lol.simeon.testify.protocol.text

import lol.simeon.testify.core.model.DisconnectReason
import lol.simeon.testify.protocol.codec.PacketReader

/**
 * Decodes disconnect packets into a human-readable reason.
 */
public object DisconnectParser {
    /**
     * Decodes a disconnect packet payload from raw frame [data].
     */
    public fun parse(data: ByteArray): DisconnectReason =
        if (data.isEmpty()) {
            DisconnectReason("Disconnected")
        } else {
            DisconnectReason(TextComponentDecoder.toPlainText(data) ?: BINARY_DISCONNECT_REASON)
        }

    /**
     * Reads and decodes the disconnect component from [reader].
     */
    public fun parse(reader: PacketReader): DisconnectReason =
        if (reader.remaining == 0) {
            DisconnectReason("Disconnected")
        } else {
            parseRaw(runCatching { reader.readString() }.getOrElse { BINARY_DISCONNECT_REASON })
        }

    /**
     * Decodes a raw JSON text component or plain-text reason.
     */
    public fun parseRaw(raw: String): DisconnectReason = DisconnectReason(TextComponentParser.toPlainText(raw), raw)

    private const val BINARY_DISCONNECT_REASON = "<binary disconnect reason>"
}
