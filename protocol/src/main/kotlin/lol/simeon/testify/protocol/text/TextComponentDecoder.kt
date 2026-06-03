package lol.simeon.testify.protocol.text

import lol.simeon.testify.protocol.codec.PacketReader

/**
 * Decodes Minecraft text component payloads used by chat, titles, disconnects, and similar packets.
 */
public object TextComponentDecoder {
    /**
     * Decodes [input] as either a legacy length-prefixed JSON/plain component or a binary tag component.
     */
    public fun toPlainText(input: ByteArray): String? {
        if (input.isEmpty()) {
            return null
        }
        return decodeLengthPrefixedString(input, allowTrailingBytes = true, requireJsonLike = true)
            ?: BinaryTagTextComponentParser.toPlainText(input)
            ?: decodeLengthPrefixedString(input, allowTrailingBytes = false, requireJsonLike = false)
    }

    private fun decodeLengthPrefixedString(
        input: ByteArray,
        allowTrailingBytes: Boolean,
        requireJsonLike: Boolean,
    ): String? =
        runCatching {
            val reader = PacketReader(input)
            val raw = reader.readString()
            if (!allowTrailingBytes && reader.remaining != 0) {
                return@runCatching null
            }
            if (requireJsonLike && !looksLikeJsonTextComponent(raw)) {
                return@runCatching null
            }
            TextComponentParser.toPlainText(raw)
        }.getOrNull()?.takeIf { it.isNotBlank() }

    private fun looksLikeJsonTextComponent(raw: String): Boolean =
        raw.firstOrNull { !it.isWhitespace() } in JSON_COMPONENT_STARTS

    private val JSON_COMPONENT_STARTS: Set<Char> = setOf('{', '[', '"')
}
