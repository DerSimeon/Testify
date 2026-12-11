package lol.simeon.testify.protocol.text

import lol.simeon.testify.protocol.nbt.BinaryTagReader

public object BinaryTagTextComponentParser {
    public fun toPlainText(input: ByteArray): String? =
        runCatching {
            render(BinaryTagReader(input).readRootTag()).takeIf { it.isNotBlank() }
        }.getOrNull()

    /** Renders an already-read binary tag component, as `PacketReader.readBinaryTag` returns it, as plain text. */
    public fun plainText(tag: Any?): String = render(tag)

    private fun render(value: Any?): String =
        when (value) {
            is String -> value
            is List<*> -> value.joinToString(separator = "", transform = ::render)
            is Map<*, *> -> renderCompound(value)
            else -> ""
        }

    private fun renderCompound(value: Map<*, *>): String =
        buildString {
            append(
                (value["text"] as? String)
                    ?: (value["translate"] as? String)
                    ?: (value["selector"] as? String).orEmpty(),
            )
            append(render(value["with"]))
            append(render(value["extra"]))
        }
}
