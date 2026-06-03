package lol.simeon.testify.protocol

import java.nio.charset.StandardCharsets
import kotlin.test.Test
import kotlin.test.assertEquals
import lol.simeon.testify.protocol.text.BinaryTagTextComponentParser

class BinaryTagTextComponentParserTest {
    @Test
    fun `flattens compound text components with with and extra children`() {
        val payload = compoundRoot(
            namedTag(TAG_STRING, "text", stringPayload("Reward ")),
            namedTag(
                TAG_LIST,
                "with",
                byteArrayOf(TAG_COMPOUND) + intBytes(1) +
                    compoundPayload(namedTag(TAG_STRING, "text", stringPayload("granted"))),
            ),
            namedTag(
                TAG_LIST,
                "extra",
                byteArrayOf(TAG_STRING) + intBytes(2) +
                    stringPayload(" to ") +
                    stringPayload("RewardBot"),
            ),
        )

        assertEquals("Reward granted to RewardBot", BinaryTagTextComponentParser.toPlainText(payload))
    }

    @Test
    fun `uses fallback text fields from binary compounds`() {
        val translatePayload = compoundRoot(namedTag(TAG_STRING, "translate", stringPayload("testify.reward")))
        val selectorPayload = compoundRoot(namedTag(TAG_STRING, "selector", stringPayload("@a")))

        assertEquals("testify.reward", BinaryTagTextComponentParser.toPlainText(translatePayload))
        assertEquals("@a", BinaryTagTextComponentParser.toPlainText(selectorPayload))
    }

    @Test
    fun `renders root strings and ignores blank primitive text`() {
        assertEquals(
            "plain",
            BinaryTagTextComponentParser.toPlainText(byteArrayOf(TAG_STRING) + stringPayload("plain")),
        )
        assertEquals(null, BinaryTagTextComponentParser.toPlainText(byteArrayOf(TAG_STRING) + stringPayload("")))
        assertEquals(null, BinaryTagTextComponentParser.toPlainText(byteArrayOf(TAG_BYTE, 1)))
    }

    @Test
    fun `returns null for malformed binary components`() {
        assertEquals(null, BinaryTagTextComponentParser.toPlainText(byteArrayOf(TAG_COMPOUND, TAG_STRING)))
    }

    private fun compoundRoot(vararg tags: ByteArray): ByteArray =
        byteArrayOf(TAG_COMPOUND) + compoundPayload(*tags)

    private fun compoundPayload(vararg tags: ByteArray): ByteArray =
        tags.fold(ByteArray(0), ByteArray::plus) + byteArrayOf(TAG_END)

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

    private companion object {
        private const val TAG_END: Byte = 0
        private const val TAG_BYTE: Byte = 1
        private const val TAG_STRING: Byte = 8
        private const val TAG_LIST: Byte = 9
        private const val TAG_COMPOUND: Byte = 10
        private const val INT_BYTE_3 = 24
        private const val INT_BYTE_2 = 16
        private const val INT_BYTE_1 = 8
    }
}
