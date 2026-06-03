package lol.simeon.testify.protocol.codec

import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.util.UUID
import lol.simeon.testify.core.model.BlockPosition

public class PacketWriter {
    private val output = ByteArrayOutputStream()

    public fun writeByte(value: Int): Unit {
        output.write(value and BYTE_MASK)
    }

    public fun writeBoolean(value: Boolean): Unit {
        writeByte(if (value) 1 else 0)
    }

    public fun writeShort(value: Int): Unit {
        writeByte(value ushr BYTE_BITS)
        writeByte(value)
    }

    public fun writeInt(value: Int): Unit {
        writeByte(value ushr INT_BYTE_3)
        writeByte(value ushr INT_BYTE_2)
        writeByte(value ushr INT_BYTE_1)
        writeByte(value)
    }

    public fun writeLong(value: Long): Unit {
        for (shift in LONG_SHIFTS) {
            writeByte((value ushr shift).toInt())
        }
    }

    public fun writeFloat(value: Float): Unit {
        writeInt(value.toRawBits())
    }

    public fun writeDouble(value: Double): Unit {
        writeLong(value.toRawBits())
    }

    public fun writeVarInt(value: Int): Unit {
        var current = value
        do {
            var temp = current and SEGMENT_BITS
            current = current ushr VARINT_SHIFT
            if (current != 0) {
                temp = temp or CONTINUE_BIT
            }
            writeByte(temp)
        } while (current != 0)
    }

    public fun writeVarLong(value: Long): Unit {
        var current = value
        do {
            var temp = (current and SEGMENT_BITS.toLong()).toInt()
            current = current ushr VARINT_SHIFT
            if (current != 0L) {
                temp = temp or CONTINUE_BIT
            }
            writeByte(temp)
        } while (current != 0L)
    }

    public fun writeString(value: String): Unit {
        val bytes = value.toByteArray(StandardCharsets.UTF_8)
        require(bytes.size <= MAX_STRING_BYTES) { "String is too long for the Minecraft protocol." }
        writeVarInt(bytes.size)
        writeBytes(bytes)
    }

    public fun writeUuid(value: UUID): Unit {
        writeLong(value.mostSignificantBits)
        writeLong(value.leastSignificantBits)
    }

    public fun writePosition(value: BlockPosition): Unit {
        val packed = ((value.x.toLong() and POSITION_XZ_MASK) shl POSITION_X_SHIFT) or
            ((value.z.toLong() and POSITION_XZ_MASK) shl POSITION_Z_SHIFT) or
            (value.y.toLong() and POSITION_Y_MASK)
        writeLong(packed)
    }

    public fun writeBytes(value: ByteArray): Unit {
        output.write(value)
    }

    public fun toByteArray(): ByteArray = output.toByteArray()

    public companion object {
        public fun packet(id: Int, block: PacketWriter.() -> Unit = {}): ByteArray =
            PacketWriter().apply {
                writeVarInt(id)
                block()
            }.toByteArray()
    }
}
