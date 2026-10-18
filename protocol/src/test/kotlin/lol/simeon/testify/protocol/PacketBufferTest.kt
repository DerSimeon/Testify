package lol.simeon.testify.protocol

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.EOFException
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import lol.simeon.testify.core.model.BlockPosition
import lol.simeon.testify.protocol.codec.PacketReader
import lol.simeon.testify.protocol.codec.PacketWriter
import lol.simeon.testify.protocol.transport.PacketTransport
import lol.simeon.testify.protocol.transport.frameBytes
import lol.simeon.testify.protocol.transport.readVarIntFrom

class PacketBufferTest {
    @Test
    fun `varint round trips signed values`() {
        val values = listOf(0, 1, 2, 127, 128, 255, 2_147_483_647, -1, -2_147_483_648)

        values.forEach { value ->
            val writer = PacketWriter().apply { writeVarInt(value) }
            assertEquals(value, PacketReader(writer.toByteArray()).readVarInt())
        }
    }

    @Test
    fun `binary tag read leaves the cursor after the tag`() {
        // Compound { "text": "hi" }, then a trailing string.
        val tag = byteArrayOf(10, 8, 0, 4) + "text".toByteArray() +
            byteArrayOf(0, 2) + "hi".toByteArray() + byteArrayOf(0)
        val reader = PacketReader(tag + PacketWriter().apply { writeString("next") }.toByteArray())

        assertEquals(mapOf("text" to "hi"), reader.readBinaryTag())
        assertEquals("next", reader.readString())
    }

    @Test
    fun `malformed varint is rejected`() {
        assertFailsWith<IllegalArgumentException> {
            PacketReader(byteArrayOf(-1, -1, -1, -1, -1, 1)).readVarInt()
        }
    }

    @Test
    fun `primitive packet fields round trip`() {
        val uuid = UUID.randomUUID()
        val bytes = PacketWriter().apply {
            writeString("hello")
            writeBoolean(true)
            writeInt(42)
            writeFloat(1.5f)
            writeDouble(2.5)
            writeUuid(uuid)
            writePosition(BlockPosition(1, 64, -2))
        }.toByteArray()
        val reader = PacketReader(bytes)

        assertEquals("hello", reader.readString())
        assertEquals(true, reader.readBoolean())
        assertEquals(42, reader.readInt())
        assertEquals(1.5f, reader.readFloat())
        assertEquals(2.5, reader.readDouble())
        assertEquals(uuid, reader.readUuid())
        assertEquals(8, reader.remaining)
    }

    @Test
    fun `varlong round trips signed values`() {
        val values = listOf(0L, 1L, 128L, Long.MAX_VALUE, -1L, Long.MIN_VALUE)

        values.forEach { value ->
            val writer = PacketWriter().apply { writeVarLong(value) }
            assertEquals(value, PacketReader(writer.toByteArray()).readVarLong())
        }
    }

    @Test
    fun `compressed transport frame round trips`() {
        val written = ByteArrayOutputStream()
        PacketTransport(ByteArrayInputStream(ByteArray(0)), written).apply {
            compressionThreshold = 1
            writeFrame(0x2A) {
                writeString("compressed")
            }
        }

        val reader = PacketTransport(ByteArrayInputStream(written.toByteArray()), ByteArrayOutputStream()).apply {
            compressionThreshold = 1
        }
        val frame = reader.readFrame()

        assertEquals(0x2A, frame.id)
        assertEquals("compressed", frame.reader().readString())
    }

    @Test
    fun `compression keeps small payloads uncompressed below threshold`() {
        val written = ByteArrayOutputStream()
        PacketTransport(ByteArrayInputStream(ByteArray(0)), written).apply {
            compressionThreshold = 128
            writeFrame(0x03) {
                writeString("small")
            }
        }

        val reader = PacketTransport(ByteArrayInputStream(written.toByteArray()), ByteArrayOutputStream()).apply {
            compressionThreshold = 128
        }

        assertEquals("small", reader.readFrame().reader().readString())
    }

    @Test
    fun `concurrent writers never interleave frames`() {
        val framesPerWriter = 50
        val written = ByteArrayOutputStream()
        val slowOutput = object : java.io.OutputStream() {
            override fun write(b: Int) = written.write(b)

            override fun write(b: ByteArray, off: Int, len: Int) {
                written.write(b, off, len)
                Thread.sleep(1)
            }
        }
        val transport = PacketTransport(ByteArrayInputStream(ByteArray(0)), slowOutput).apply {
            compressionThreshold = 128
        }
        val writers = listOf(0x10, 0x20).map { packetId ->
            Thread {
                repeat(framesPerWriter) { index ->
                    transport.writeFrame(packetId) { writeVarInt(index) }
                }
            }
        }
        writers.forEach(Thread::start)
        writers.forEach(Thread::join)

        val reader = PacketTransport(ByteArrayInputStream(written.toByteArray()), ByteArrayOutputStream()).apply {
            compressionThreshold = 128
        }
        val frames = List(framesPerWriter * 2) { reader.readFrame() }
        listOf(0x10, 0x20).forEach { packetId ->
            val indices = frames.filter { it.id == packetId }.map { it.reader().readVarInt() }
            assertEquals((0 until framesPerWriter).toList(), indices)
        }
    }

    @Test
    fun `transport rejects truncated frames`() {
        val packet = PacketWriter().apply {
            writeVarInt(4)
            writeBytes(byteArrayOf(1, 2))
        }.toByteArray()

        assertFailsWith<EOFException> {
            PacketTransport(ByteArrayInputStream(packet), ByteArrayOutputStream()).readFrame()
        }
    }

    @Test
    fun `frame bytes include packet id and payload`() {
        val frame = frameBytes(0x12) {
            writeBytes(byteArrayOf(1, 2, 3))
        }

        val input = ByteArrayInputStream(frame)
        val length = readVarIntFrom(input)
        val payload = input.readNBytes(length)
        val reader = PacketReader(payload)
        assertEquals(0x12, reader.readVarInt())
        assertContentEquals(byteArrayOf(1, 2, 3), reader.readRemainingBytes())
    }
}
