package lol.simeon.testify.protocol.codec

import java.nio.charset.StandardCharsets
import java.util.UUID
import lol.simeon.testify.protocol.nbt.BinaryTagReader

public class PacketReader(
    private val input: ByteArray,
) {
    private var cursor = 0

    public val remaining: Int get() = input.size - cursor

    public fun readByte(): Int {
        require(remaining > 0) { "Unexpected end of packet." }
        return input[cursor++].toInt() and BYTE_MASK
    }

    public fun readBoolean(): Boolean = readByte() != 0

    public fun readShort(): Int = (readByte() shl BYTE_BITS) or readByte()

    public fun readInt(): Int =
        (readByte() shl INT_BYTE_3) or
            (readByte() shl INT_BYTE_2) or
            (readByte() shl INT_BYTE_1) or
            readByte()

    public fun readLong(): Long {
        var value = 0L
        for (shift in LONG_SHIFTS) {
            value = value or (readByte().toLong() shl shift)
        }
        return value
    }

    public fun readFloat(): Float = Float.fromBits(readInt())

    public fun readDouble(): Double = Double.fromBits(readLong())

    public fun readVarInt(): Int {
        var value = 0
        var position = 0
        var current: Int
        do {
            current = readByte()
            value = value or ((current and SEGMENT_BITS) shl position)
            require((current and CONTINUE_BIT) == 0 || position < VARINT_MAX_BITS - VARINT_SHIFT) {
                "VarInt is too large."
            }
            position += VARINT_SHIFT
        } while ((current and CONTINUE_BIT) == CONTINUE_BIT)
        return value
    }

    public fun readVarLong(): Long {
        var value = 0L
        var position = 0
        var current: Int
        do {
            current = readByte()
            value = value or ((current and SEGMENT_BITS).toLong() shl position)
            require((current and CONTINUE_BIT) == 0 || position < VARLONG_MAX_BITS - VARINT_SHIFT) {
                "VarLong is too large."
            }
            position += VARINT_SHIFT
        } while ((current and CONTINUE_BIT) == CONTINUE_BIT)
        return value
    }

    public fun readString(maxBytes: Int = MAX_STRING_BYTES): String {
        val length = readVarInt()
        require(length in 0..maxBytes) { "Invalid string length $length." }
        val bytes = readBytes(length)
        return String(bytes, StandardCharsets.UTF_8)
    }

    /** Reads one network binary tag (type byte, no root name), the encoding of modern text components. */
    public fun readBinaryTag(): Any? {
        val tags = BinaryTagReader(input.copyOfRange(cursor, input.size))
        return tags.readRootTag().also { cursor += tags.bytesRead }
    }

    public fun readUuid(): UUID = UUID(readLong(), readLong())

    public fun readBytes(length: Int): ByteArray {
        require(length >= 0) { "Cannot read a negative byte count." }
        require(remaining >= length) { "Unexpected end of packet." }
        return input.copyOfRange(cursor, cursor + length).also {
            cursor += length
        }
    }

    public fun readRemainingBytes(): ByteArray = readBytes(remaining)
}
