package lol.simeon.testify.protocol.status

import java.net.InetSocketAddress
import java.net.Socket
import kotlin.random.Random
import lol.simeon.testify.core.annotation.TestifyPreview
import lol.simeon.testify.core.model.MinecraftVersion
import lol.simeon.testify.core.model.ServerAddress
import lol.simeon.testify.core.model.StatusResponse
import lol.simeon.testify.protocol.registry.StatusPackets
import lol.simeon.testify.protocol.transport.PacketTransport

@OptIn(TestifyPreview::class)
public class StatusClient(
    private val connectTimeoutMillis: Int = DEFAULT_CONNECT_TIMEOUT_MILLIS,
    private val readTimeoutMillis: Int = DEFAULT_READ_TIMEOUT_MILLIS,
) {
    public fun ping(address: ServerAddress, version: MinecraftVersion): StatusResponse =
        Socket().use { socket ->
            socket.soTimeout = readTimeoutMillis
            socket.connect(InetSocketAddress(address.host, address.port), connectTimeoutMillis)
            val transport = PacketTransport(socket.getInputStream(), socket.getOutputStream())
            transport.writeHandshake(address, version, NEXT_STATE_STATUS)
            transport.writeFrame(StatusPackets.STATUS_REQUEST_SERVERBOUND)
            val response = transport.readFrame()
            require(response.id == StatusPackets.STATUS_RESPONSE_CLIENTBOUND) {
                "Expected status response packet but got 0x${response.id.toString(16)}."
            }
            val status = StatusParser.parse(response.reader().readString())
            val token = Random.nextLong()
            transport.writeFrame(StatusPackets.PING_REQUEST_SERVERBOUND) {
                writeLong(token)
            }
            val pong = transport.readFrame()
            require(pong.id == StatusPackets.PONG_RESPONSE_CLIENTBOUND) {
                "Expected pong packet but got 0x${pong.id.toString(16)}."
            }
            require(pong.reader().readLong() == token) { "Server returned an unexpected pong token." }
            status
        }

    private companion object {
        private const val DEFAULT_CONNECT_TIMEOUT_MILLIS = 5000
        private const val DEFAULT_READ_TIMEOUT_MILLIS = 10000
    }
}

@OptIn(TestifyPreview::class)
public fun PacketTransport.writeHandshake(
    address: ServerAddress,
    version: MinecraftVersion,
    nextState: Int,
): Unit {
    writeFrame(StatusPackets.HANDSHAKE_SERVERBOUND) {
        writeVarInt(version.protocolVersion)
        writeString(address.host)
        writeShort(address.port)
        writeVarInt(nextState)
    }
}

public const val NEXT_STATE_STATUS: Int = 1
public const val NEXT_STATE_LOGIN: Int = 2
