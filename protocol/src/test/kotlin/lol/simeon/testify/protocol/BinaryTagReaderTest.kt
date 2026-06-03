package lol.simeon.testify.protocol

import java.nio.charset.StandardCharsets
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import lol.simeon.testify.protocol.nbt.BinaryTagReader

class BinaryTagReaderTest {
    @Test
    fun `reads primitive root tags`() {
        assertEquals(7.toByte(), BinaryTagReader(byteArrayOf(TAG_BYTE, 7)).readRootTag())
        assertEquals(258.toShort(), BinaryTagReader(byteArrayOf(TAG_SHORT, 1, 2)).readRootTag())
        assertEquals(16909060, BinaryTagReader(byteArrayOf(TAG_INT, 1, 2, 3, 4)).readRootTag())
        assertEquals(72623859790382856L, BinaryTagReader(byteArrayOf(TAG_LONG, 1, 2, 3, 4, 5, 6, 7, 8)).readRootTag())
        assertEquals(1.5f, BinaryTagReader(byteArrayOf(TAG_FLOAT) + intBytes(1.5f.toBits())).readRootTag())
        assertEquals(2.25, BinaryTagReader(byteArrayOf(TAG_DOUBLE) + longBytes(2.25.toBits())).readRootTag())
        assertEquals("hello", BinaryTagReader(byteArrayOf(TAG_STRING) + stringPayload("hello")).readRootTag())
    }

    @Test
    fun `reads arrays lists and compounds`() {
        val byteArrayTag = BinaryTagReader(byteArrayOf(TAG_BYTE_ARRAY) + intBytes(3) + byteArrayOf(1, 2, 3))
            .readRootTag()
        val intArrayTag = BinaryTagReader(byteArrayOf(TAG_INT_ARRAY) + intBytes(2) + intBytes(4) + intBytes(5))
            .readRootTag()
        val longArrayTag = BinaryTagReader(byteArrayOf(TAG_LONG_ARRAY) + intBytes(1) + longBytes(6L))
            .readRootTag()
        val listTag = BinaryTagReader(
            byteArrayOf(TAG_LIST, TAG_STRING) + intBytes(2) + stringPayload("a") + stringPayload("b"),
        ).readRootTag()
        val compoundTag = BinaryTagReader(
            byteArrayOf(TAG_COMPOUND) +
                namedTag(TAG_STRING, "text", stringPayload("Reward")) +
                namedTag(TAG_INT, "amount", intBytes(1)) +
                byteArrayOf(TAG_END),
        ).readRootTag()

        assertContentEquals(byteArrayOf(1, 2, 3), byteArrayTag as ByteArray)
        assertContentEquals(intArrayOf(4, 5), intArrayTag as IntArray)
        assertContentEquals(longArrayOf(6L), longArrayTag as LongArray)
        assertEquals(listOf("a", "b"), listTag)
        assertEquals(mapOf("text" to "Reward", "amount" to 1), compoundTag)
    }

    @Test
    fun `reads empty root tag`() {
        assertEquals(null, BinaryTagReader(byteArrayOf(TAG_END)).readRootTag())
    }

    @Test
    fun `rejects malformed root tags`() {
        assertFailsWith<IllegalArgumentException> {
            BinaryTagReader(byteArrayOf()).readRootTag()
        }
        assertFailsWith<IllegalStateException> {
            BinaryTagReader(byteArrayOf(TAG_UNSUPPORTED)).readRootTag()
        }
        assertFailsWith<IllegalArgumentException> {
            BinaryTagReader(byteArrayOf(TAG_STRING, 0, 5, 'h'.code.toByte())).readRootTag()
        }
    }

    private fun namedTag(type: Byte, name: String, payload: ByteArray): ByteArray =
        byteArrayOf(type) + stringPayload(name) + payload

    private fun stringPayload(value: String): ByteArray {
        val bytes = value.toByteArray(StandardCharsets.UTF_8)
        return byteArrayOf((bytes.size ushr Byte.SIZE_BITS).toByte(), bytes.size.toByte()) + bytes
    }

    private fun intBytes(value: Int): ByteArray =
        byteArrayOf(
            (value ushr INT_BYTE_3).toByte(),
            (value ushr INT_BYTE_2).toByte(),
            (value ushr INT_BYTE_1).toByte(),
            value.toByte(),
        )

    private fun longBytes(value: Long): ByteArray =
        ByteArray(Long.SIZE_BYTES) { index ->
            (value ushr ((Long.SIZE_BYTES - index - 1) * Byte.SIZE_BITS)).toByte()
        }

    private companion object {
        private const val TAG_END: Byte = 0
        private const val TAG_BYTE: Byte = 1
        private const val TAG_SHORT: Byte = 2
        private const val TAG_INT: Byte = 3
        private const val TAG_LONG: Byte = 4
        private const val TAG_FLOAT: Byte = 5
        private const val TAG_DOUBLE: Byte = 6
        private const val TAG_BYTE_ARRAY: Byte = 7
        private const val TAG_STRING: Byte = 8
        private const val TAG_LIST: Byte = 9
        private const val TAG_COMPOUND: Byte = 10
        private const val TAG_INT_ARRAY: Byte = 11
        private const val TAG_LONG_ARRAY: Byte = 12
        private const val TAG_UNSUPPORTED: Byte = 99
        private const val INT_BYTE_3 = 24
        private const val INT_BYTE_2 = 16
        private const val INT_BYTE_1 = 8
    }
}
