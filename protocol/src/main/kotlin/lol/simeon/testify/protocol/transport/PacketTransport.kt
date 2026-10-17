package lol.simeon.testify.protocol.transport

import java.io.EOFException
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.Deflater
import java.util.zip.Inflater
import lol.simeon.testify.core.annotation.TestifyPreview
import lol.simeon.testify.protocol.codec.CONTINUE_BIT
import lol.simeon.testify.protocol.codec.PacketReader
import lol.simeon.testify.protocol.codec.PacketWriter
import lol.simeon.testify.protocol.codec.SEGMENT_BITS
import lol.simeon.testify.protocol.codec.VARINT_MAX_BITS
import lol.simeon.testify.protocol.codec.VARINT_SHIFT

@TestifyPreview
public class PacketTransport(
    private val input: InputStream,
    private val output: OutputStream,
) {
    public var compressionThreshold: Int = NO_COMPRESSION

    public fun readFrame(): PacketFrame {
        val packetLength = readVarIntFrom(input)
        val packetBytes = input.readExactly(packetLength)
        val payload = if (compressionThreshold >= 0) {
            decompressPacket(packetBytes)
        } else {
            packetBytes
        }
        val reader = PacketReader(payload)
        val packetId = reader.readVarInt()
        return PacketFrame(packetId, reader.readRemainingBytes())
    }

    public fun writeFrame(packetId: Int, block: PacketWriter.() -> Unit = {}): Unit {
        writePayload(PacketWriter.packet(packetId, block))
    }

    // Synchronized because the bot's reader thread answers keep-alives and teleports while tests send actions.
    @Synchronized
    public fun writePayload(payload: ByteArray): Unit {
        val frame = if (compressionThreshold >= 0) {
            compressPacket(payload)
        } else {
            payload
        }
        output.write(PacketWriter().apply { writeVarInt(frame.size) }.toByteArray())
        output.write(frame)
        output.flush()
    }

    private fun compressPacket(payload: ByteArray): ByteArray =
        if (payload.size < compressionThreshold) {
            PacketWriter().apply {
                writeVarInt(0)
                writeBytes(payload)
            }.toByteArray()
        } else {
            PacketWriter().apply {
                writeVarInt(payload.size)
                writeBytes(deflate(payload))
            }.toByteArray()
        }

    private fun decompressPacket(packetBytes: ByteArray): ByteArray {
        val reader = PacketReader(packetBytes)
        val uncompressedLength = reader.readVarInt()
        val data = reader.readRemainingBytes()
        if (uncompressedLength == 0) {
            return data
        }
        return inflate(data, uncompressedLength)
    }

    public companion object {
        public const val NO_COMPRESSION: Int = -1
    }
}

public fun frameBytes(packetId: Int, block: PacketWriter.() -> Unit = {}): ByteArray {
    val payload = PacketWriter.packet(packetId, block)
    return PacketWriter().apply {
        writeVarInt(payload.size)
        writeBytes(payload)
    }.toByteArray()
}

public fun readVarIntFrom(input: InputStream): Int {
    var value = 0
    var position = 0
    var current: Int
    do {
        current = input.read()
        if (current == -1) {
            throw EOFException("Unexpected end of stream while reading VarInt.")
        }
        value = value or ((current and SEGMENT_BITS) shl position)
        require((current and CONTINUE_BIT) == 0 || position < VARINT_MAX_BITS - VARINT_SHIFT) {
            "VarInt is too large."
        }
        position += VARINT_SHIFT
    } while ((current and CONTINUE_BIT) == CONTINUE_BIT)
    return value
}

private fun InputStream.readExactly(length: Int): ByteArray {
    val bytes = ByteArray(length)
    var offset = 0
    while (offset < length) {
        val read = read(bytes, offset, length - offset)
        if (read == -1) {
            throw EOFException("Unexpected end of stream.")
        }
        offset += read
    }
    return bytes
}

private fun deflate(input: ByteArray): ByteArray {
    val deflater = Deflater()
    deflater.setInput(input)
    deflater.finish()
    val buffer = ByteArray(input.size.coerceAtLeast(DEFAULT_BUFFER_SIZE))
    val length = deflater.deflate(buffer)
    deflater.end()
    return buffer.copyOf(length)
}

private fun inflate(input: ByteArray, expectedLength: Int): ByteArray {
    val inflater = Inflater()
    inflater.setInput(input)
    val output = ByteArray(expectedLength)
    val length = inflater.inflate(output)
    inflater.end()
    require(length == expectedLength) {
        "Inflated packet length $length did not match expected length $expectedLength."
    }
    return output
}
