package lol.simeon.testify.client.bot

import java.net.SocketTimeoutException
import lol.simeon.testify.core.annotation.TestifyPreview
import lol.simeon.testify.core.model.BotProfile
import lol.simeon.testify.core.model.MinecraftVersion
import lol.simeon.testify.core.model.ServerAddress
import lol.simeon.testify.protocol.exception.ServerDisconnectException
import lol.simeon.testify.protocol.exception.UnsupportedOnlineModeException
import lol.simeon.testify.protocol.registry.ConfigurationPackets
import lol.simeon.testify.protocol.registry.LoginPackets
import lol.simeon.testify.protocol.status.NEXT_STATE_LOGIN
import lol.simeon.testify.protocol.status.writeHandshake
import lol.simeon.testify.protocol.text.DisconnectParser
import lol.simeon.testify.protocol.transport.PacketFrame
import lol.simeon.testify.protocol.transport.PacketTransport

@OptIn(TestifyPreview::class)
internal class OfflineLoginFlow(
    private val address: ServerAddress,
    private val version: MinecraftVersion,
    private val profile: BotProfile,
    private val locale: String,
) {
    fun enterPlay(transport: PacketTransport) {
        transport.writeHandshake(address, version, NEXT_STATE_LOGIN)
        transport.writeFrame(LoginPackets.LOGIN_START_SERVERBOUND) {
            writeString(profile.name)
            writeUuid(profile.uuid)
        }
        var loginSucceeded = false
        repeat(MAX_LOGIN_PACKETS) {
            val frame = readLoginFrameOrTimeout(transport, loginSucceeded) ?: return
            when {
                isDisconnect(frame, loginSucceeded) -> handleLoginOrConfigurationDisconnect(frame)
                loginSucceeded && frame.id == ConfigurationPackets.FINISH_CONFIGURATION_CLIENTBOUND -> {
                    transport.writeFrame(ConfigurationPackets.FINISH_CONFIGURATION_SERVERBOUND)
                    return
                }
                loginSucceeded -> handleConfigurationFrame(frame, transport)
                !loginSucceeded && frame.id == LoginPackets.ENCRYPTION_REQUEST_CLIENTBOUND -> {
                    throw UnsupportedOnlineModeException()
                }
                !loginSucceeded && frame.id == LoginPackets.SET_COMPRESSION_CLIENTBOUND -> {
                    transport.compressionThreshold = frame.reader().readVarInt()
                }
                !loginSucceeded && frame.id == LoginPackets.LOGIN_PLUGIN_REQUEST_CLIENTBOUND -> {
                    respondToLoginPluginRequest(frame, transport)
                }
                !loginSucceeded && frame.id == LoginPackets.LOGIN_SUCCESS_CLIENTBOUND -> {
                    loginSucceeded = true
                    transport.writeFrame(LoginPackets.LOGIN_ACKNOWLEDGED_SERVERBOUND)
                    sendClientInformation(transport)
                }
            }
        }
    }

    private fun handleConfigurationFrame(frame: PacketFrame, transport: PacketTransport) {
        when (frame.id) {
            ConfigurationPackets.KEEP_ALIVE_CLIENTBOUND -> {
                val keepAliveId = frame.reader().readLong()
                transport.writeFrame(ConfigurationPackets.KEEP_ALIVE_SERVERBOUND) {
                    writeLong(keepAliveId)
                }
            }
            ConfigurationPackets.PING_CLIENTBOUND -> {
                frame.reader().readInt()
            }
            ConfigurationPackets.selectKnownPacksClientbound(version) -> {
                transport.writeFrame(ConfigurationPackets.SELECT_KNOWN_PACKS_SERVERBOUND) {
                    writeBytes(frame.data)
                }
            }
        }
    }

    private fun isDisconnect(frame: PacketFrame, loginSucceeded: Boolean): Boolean =
        if (loginSucceeded) {
            frame.id == ConfigurationPackets.DISCONNECT_CLIENTBOUND
        } else {
            frame.id == LoginPackets.DISCONNECT_CLIENTBOUND
    }

    private fun handleLoginOrConfigurationDisconnect(frame: PacketFrame) {
        val reason = DisconnectParser.parse(frame.data)
        throw ServerDisconnectException(reason)
    }

    private fun readLoginFrameOrTimeout(transport: PacketTransport, loginSucceeded: Boolean): PacketFrame? =
        try {
            transport.readFrame()
        } catch (timeout: SocketTimeoutException) {
            if (loginSucceeded) null else throw timeout
        }

    private fun respondToLoginPluginRequest(frame: PacketFrame, transport: PacketTransport) {
        val reader = frame.reader()
        val messageId = reader.readVarInt()
        transport.writeFrame(LoginPackets.LOGIN_PLUGIN_RESPONSE_SERVERBOUND) {
            writeVarInt(messageId)
            writeBoolean(false)
        }
    }

    private fun sendClientInformation(transport: PacketTransport) {
        transport.writeFrame(ConfigurationPackets.CLIENT_INFORMATION_SERVERBOUND) {
            writeString(locale)
            writeByte(DEFAULT_VIEW_DISTANCE)
            writeVarInt(CHAT_MODE_ENABLED)
            writeBoolean(true)
            writeByte(ALL_SKIN_PARTS)
            writeVarInt(MAIN_HAND_RIGHT)
            writeBoolean(false)
            writeBoolean(true)
            writeVarInt(PARTICLES_ALL)
        }
    }

    private companion object {
        private const val MAX_LOGIN_PACKETS = 128
        private const val DEFAULT_VIEW_DISTANCE = 10
        private const val CHAT_MODE_ENABLED = 0
        private const val ALL_SKIN_PARTS = 0x7F
        private const val MAIN_HAND_RIGHT = 1
        private const val PARTICLES_ALL = 0
    }
}
