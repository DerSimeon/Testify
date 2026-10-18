package lol.simeon.testify.protocol

import java.nio.charset.StandardCharsets
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import lol.simeon.testify.core.model.MinecraftVersion
import lol.simeon.testify.protocol.codec.PacketReader
import lol.simeon.testify.protocol.codec.PacketWriter
import lol.simeon.testify.protocol.exception.UnsupportedOnlineModeException
import lol.simeon.testify.protocol.registry.ProtocolRegistry
import lol.simeon.testify.protocol.registry.ProtocolState
import lol.simeon.testify.protocol.registry.StatusPackets
import lol.simeon.testify.protocol.status.StatusParser
import lol.simeon.testify.protocol.text.BinaryTagTextComponentParser
import lol.simeon.testify.protocol.text.DisconnectParser
import lol.simeon.testify.protocol.text.TextComponentDecoder
import lol.simeon.testify.protocol.text.TextComponentParser

class ProtocolParserTest {
    @Test
    fun `status parser reads version players and description`() {
        val uuid = UUID.randomUUID()
        val raw = """
            {
              "version": {"name": "1.21.11", "protocol": 774},
              "players": {
                "max": 20,
                "online": 1,
                "sample": [{"name": "Simeon", "id": "$uuid"}]
              },
              "description": {"text": "Test server"},
              "enforcesSecureChat": false
            }
        """.trimIndent()

        val parsed = StatusParser.parse(raw)

        assertEquals("1.21.11", parsed.version.name)
        assertEquals(774, parsed.version.protocol)
        assertEquals(1, parsed.players.online)
        assertEquals(20, parsed.players.max)
        assertEquals("Simeon", parsed.players.sample.single().name)
        assertEquals("Test server", parsed.description)
        assertEquals(false, parsed.enforcesSecureChat)
    }

    @Test
    fun `disconnect parser extracts text component`() {
        val packet = PacketWriter().apply {
            writeString("""{"text":"Server closed"}""")
        }.toByteArray()

        assertEquals("Server closed", DisconnectParser.parse(PacketReader(packet)).message)
        assertEquals("Server closed", DisconnectParser.parse(packet).message)
    }

    @Test
    fun `disconnect parser extracts binary component payload`() {
        val packet = binaryStringRootTag("You were kicked")

        assertEquals("You were kicked", DisconnectParser.parse(packet).message)
    }

    @Test
    fun `text component decoder accepts json components with trailing fields`() {
        val packet = PacketWriter().apply {
            writeString("""{"text":"Warning received"}""")
            writeBoolean(false)
        }.toByteArray()

        assertEquals("Warning received", TextComponentDecoder.toPlainText(packet))
    }

    @Test
    fun `text component decoder handles empty and plain string payloads`() {
        val packet = PacketWriter().apply {
            writeString("Plain disconnect")
        }.toByteArray()

        assertEquals(null, TextComponentDecoder.toPlainText(ByteArray(0)))
        assertEquals("Plain disconnect", TextComponentDecoder.toPlainText(packet))
    }

    @Test
    fun `text component parser flattens arrays extras and fallback values`() {
        val raw = """
            [
              {"text":"Reward ","extra":[{"text":"granted"}]},
              {"translate":"chat.type.text","extra":[{"selector":"@a"}]},
              {"keybind":"key.jump"},
              {"nbt":"Inventory[0]"}
            ]
        """.trimIndent()

        assertEquals("Reward grantedchat.type.text@akey.jumpInventory[0]", TextComponentParser.toPlainText(raw))
        assertEquals("plain text", TextComponentParser.toPlainText("plain text"))
    }

    @Test
    fun `binary tag text component parser reads collapsed string components`() {
        val payload = binaryStringRootTag("Reward granted: diamond") + byteArrayOf(0)

        assertEquals("Reward granted: diamond", BinaryTagTextComponentParser.toPlainText(payload))
    }

    @Test
    fun `registry exposes supported version packets`() {
        val registry = ProtocolRegistry.forVersion(MinecraftVersion.V26_1_2)

        assertEquals(MinecraftVersion.V26_1_2, registry.version)
        assertEquals(0x07, registry.play.chatCommandServerbound)
        assertEquals(StatusPackets.STATUS_REQUEST_SERVERBOUND, registry.status.STATUS_REQUEST_SERVERBOUND)
    }

    @Test
    fun `protocol states and offline auth error are explicit`() {
        assertEquals(
            listOf(
                ProtocolState.HANDSHAKE,
                ProtocolState.STATUS,
                ProtocolState.LOGIN,
                ProtocolState.CONFIGURATION,
                ProtocolState.PLAY,
            ),
            ProtocolState.entries,
        )
        assertEquals(
            "The server requested online-mode encryption. Testify v1 supports offline/local servers only.",
            UnsupportedOnlineModeException().message,
        )
    }

    private fun binaryStringRootTag(value: String): ByteArray {
        val bytes = value.toByteArray(StandardCharsets.UTF_8)
        return byteArrayOf(
            TAG_STRING,
            (bytes.size ushr Byte.SIZE_BITS).toByte(),
            bytes.size.toByte(),
        ) + bytes
    }

    private companion object {
        private const val TAG_STRING: Byte = 8
    }
}
