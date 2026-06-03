package lol.simeon.testify.helper.session

import java.net.InetSocketAddress
import java.net.Socket
import java.nio.charset.StandardCharsets
import lol.simeon.testify.core.annotation.TestifyPreview
import lol.simeon.testify.helper.api.HelperRequest
import lol.simeon.testify.helper.api.HelperResponse

/**
 * Blocking localhost TCP client for the Testify helper plugin control channel.
 */
@OptIn(TestifyPreview::class)
internal class TcpHelperClient(
    private val host: String,
    private val port: Int,
    private val token: String,
) {
    /**
     * Sends [request] to the helper plugin and decodes the response.
     */
    fun execute(request: HelperRequest): HelperResponse =
        Socket().use { socket ->
            socket.connect(InetSocketAddress(host, port), CONNECT_TIMEOUT_MILLIS)
            socket.soTimeout = READ_TIMEOUT_MILLIS
            val writer = socket.getOutputStream().bufferedWriter(StandardCharsets.UTF_8)
            val reader = socket.getInputStream().bufferedReader(StandardCharsets.UTF_8)
            val authenticatedRequest = request.copy(
                protocolVersion = HelperRequest.HELPER_PROTOCOL_VERSION,
                token = token,
            )
            writer.write(HelperJson.format.encodeToString(HelperRequest.serializer(), authenticatedRequest))
            writer.newLine()
            writer.flush()
            val response = requireNotNull(reader.readLine()) { "Helper plugin closed the connection." }
            HelperJson.format.decodeFromString(HelperResponse.serializer(), response)
        }

    private companion object {
        private const val CONNECT_TIMEOUT_MILLIS = 2_000
        private const val READ_TIMEOUT_MILLIS = 10_000
    }
}
