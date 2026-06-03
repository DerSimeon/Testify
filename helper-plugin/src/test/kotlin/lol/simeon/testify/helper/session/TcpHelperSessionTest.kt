package lol.simeon.testify.helper.session

import java.net.Socket
import java.nio.charset.StandardCharsets
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import lol.simeon.testify.helper.api.HelperRequest
import lol.simeon.testify.helper.api.HelperRequestType
import lol.simeon.testify.helper.api.HelperResponse
import lol.simeon.testify.helper.backend.InMemoryHelperBackend

class TcpHelperSessionTest {
    @Test
    fun `serves helper requests over localhost tcp`() {
        val local = HelperSession(InMemoryHelperBackend())
        TcpHelperServer(local::execute).use { server ->
            server.start()
            val remote = HelperSession.remote("127.0.0.1", server.port, server.token)

            val response = remote.execute(HelperRequest(HelperRequestType.PING))

            assertEquals(true, response.success)
            assertEquals("pong", response.message)
        }
    }

    @Test
    fun `rejects requests with the wrong helper token`() {
        val local = HelperSession(InMemoryHelperBackend())
        TcpHelperServer(local::execute).use { server ->
            server.start()
            val remote = HelperSession.remote("127.0.0.1", server.port, "wrong-token")

            val response = remote.execute(HelperRequest(HelperRequestType.PING))

            assertEquals(false, response.success)
            assertEquals("Helper authentication failed.", response.message)
        }
    }

    @Test
    fun `creates unique url safe helper tokens`() {
        val first = TcpHelperServer.createToken()
        val second = TcpHelperServer.createToken()

        assertNotEquals(first, second)
        assertTrue(first.matches(Regex("[A-Za-z0-9_-]+")))
        assertTrue(second.matches(Regex("[A-Za-z0-9_-]+")))
    }

    @Test
    fun `rejects duplicate starts`() {
        TcpHelperServer(handler = { HelperResponse(true, "ok") }).use { server ->
            server.start()

            assertFailsWith<IllegalStateException> {
                server.start()
            }
        }
    }

    @Test
    fun `rejects unsupported helper protocol versions before invoking handler`() {
        var handled = false
        TcpHelperServer({ request ->
            handled = true
            HelperResponse(true, request.token ?: "missing")
        }).use { server ->
            server.start()

            val response = sendRaw(
                server.port,
                HelperRequest(
                    type = HelperRequestType.PING,
                    protocolVersion = HelperRequest.HELPER_PROTOCOL_VERSION + 1,
                    token = server.token,
                ),
            )

            assertEquals(false, response.success)
            assertEquals("Unsupported helper protocol version: 2.", response.message)
            assertEquals(false, handled)
        }
    }

    @Test
    fun `removes helper token before dispatching to handler`() {
        TcpHelperServer({ request -> HelperResponse(true, request.token ?: "stripped") }).use { server ->
            server.start()

            val response = sendRaw(
                server.port,
                HelperRequest(
                    type = HelperRequestType.PING,
                    token = server.token,
                ),
            )

            assertEquals(true, response.success)
            assertEquals("stripped", response.message)
        }
    }

    private fun sendRaw(port: Int, request: HelperRequest): HelperResponse =
        Socket("127.0.0.1", port).use { socket ->
            val writer = socket.getOutputStream().bufferedWriter(StandardCharsets.UTF_8)
            val reader = socket.getInputStream().bufferedReader(StandardCharsets.UTF_8)
            writer.write(HelperJson.format.encodeToString(HelperRequest.serializer(), request))
            writer.newLine()
            writer.flush()
            HelperJson.format.decodeFromString(HelperResponse.serializer(), reader.readLine())
        }
}
