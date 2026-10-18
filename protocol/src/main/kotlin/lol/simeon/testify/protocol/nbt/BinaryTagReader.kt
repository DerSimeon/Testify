package lol.simeon.testify.protocol.nbt

import java.nio.charset.StandardCharsets

public class BinaryTagReader(
    private val input: ByteArray,
) {
    private var cursor = 0

    /** Number of bytes consumed so far. */
    public val bytesRead: Int get() = cursor

    public fun readRootTag(): Any? {
        val type = readUnsignedByte()
        return if (type == TAG_END) null else readPayload(type)
    }

    private fun readPayload(type: Int): Any? =
        when (type) {
            TAG_BYTE -> readByte().toByte()
            TAG_SHORT -> readShort().toShort()
            TAG_INT -> readInt()
            TAG_LONG -> readLong()
            TAG_FLOAT -> Float.fromBits(readInt())
            TAG_DOUBLE -> Double.fromBits(readLong())
            TAG_BYTE_ARRAY -> ByteArray(readInt()) { readByte().toByte() }
            TAG_STRING -> readString()
            TAG_LIST -> readList()
            TAG_COMPOUND -> readCompound()
            TAG_INT_ARRAY -> IntArray(readInt()) { readInt() }
            TAG_LONG_ARRAY -> LongArray(readInt()) { readLong() }
            else -> error("Unsupported NBT tag type $type.")
        }

    private fun readList(): List<Any?> {
        val elementType = readUnsignedByte()
        val length = readInt()
        return List(length) { readPayload(elementType) }
    }

    private fun readCompound(): Map<String, Any?> {
        val values = linkedMapOf<String, Any?>()
        while (true) {
            val type = readUnsignedByte()
            if (type == TAG_END) {
                return values
            }
            values[readString()] = readPayload(type)
        }
    }

    private fun readString(): String {
        val length = readUnsignedShort()
        val bytes = readBytes(length)
        return String(bytes, StandardCharsets.UTF_8)
    }

    private fun readLong(): Long {
        var value = 0L
        repeat(Long.SIZE_BYTES) {
            value = (value shl Byte.SIZE_BITS) or readUnsignedByte().toLong()
        }
        return value
    }

    private fun readInt(): Int =
        (readUnsignedByte() shl INT_BYTE_3) or
            (readUnsignedByte() shl INT_BYTE_2) or
            (readUnsignedByte() shl INT_BYTE_1) or
            readUnsignedByte()

    private fun readShort(): Int =
        (readUnsignedByte() shl Byte.SIZE_BITS) or readUnsignedByte()

    private fun readUnsignedShort(): Int = readShort()

    private fun readByte(): Int {
        require(cursor < input.size) { "Unexpected end of NBT payload." }
        return input[cursor++].toInt()
    }

    private fun readUnsignedByte(): Int = readByte() and BYTE_MASK

    private fun readBytes(length: Int): ByteArray {
        require(length >= 0) { "Cannot read a negative NBT byte count." }
        require(cursor + length <= input.size) { "Unexpected end of NBT payload." }
        val bytes = input.copyOfRange(cursor, cursor + length)
        cursor += length
        return bytes
    }

    private companion object {
        private const val TAG_END = 0
        private const val TAG_BYTE = 1
        private const val TAG_SHORT = 2
        private const val TAG_INT = 3
        private const val TAG_LONG = 4
        private const val TAG_FLOAT = 5
        private const val TAG_DOUBLE = 6
        private const val TAG_BYTE_ARRAY = 7
        private const val TAG_STRING = 8
        private const val TAG_LIST = 9
        private const val TAG_COMPOUND = 10
        private const val TAG_INT_ARRAY = 11
        private const val TAG_LONG_ARRAY = 12
        private const val BYTE_MASK = 0xFF
        private const val INT_BYTE_3 = 24
        private const val INT_BYTE_2 = 16
        private const val INT_BYTE_1 = 8
    }
}
