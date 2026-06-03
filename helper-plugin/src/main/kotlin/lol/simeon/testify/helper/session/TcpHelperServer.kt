package lol.simeon.testify.helper.session

import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketException
import java.security.SecureRandom
import java.nio.charset.StandardCharsets
import java.util.Base64
import kotlin.concurrent.thread
import lol.simeon.testify.core.annotation.TestifyPreview
import lol.simeon.testify.helper.api.HelperRequest
import lol.simeon.testify.helper.api.HelperResponse

/**
 * Local-only TCP server used by the helper plugin to receive test-scoped requests.
 */
@OptIn(TestifyPreview::class)
internal class TcpHelperServer(
    private val handler: (HelperRequest) -> HelperResponse,
    val token: String = createToken(),
) : AutoCloseable {
    private val serverSocket = ServerSocket(0, BACKLOG, InetAddress.getLoopbackAddress())

    @Volatile
    private var running: Boolean = false

    @Volatile
    private var acceptThread: Thread? = null

    /** The local port bound by this server. */
    val port: Int get() = serverSocket.localPort

    /** Starts accepting helper requests. */
    fun start() {
        check(!running) { "Helper control server is already running." }
        running = true
        acceptThread = thread(start = true, isDaemon = true, name = "testify-helper-control") {
            while (running) {
                try {
                    serverSocket.accept().use(::handle)
                } catch (closed: SocketException) {
                    if (running) throw closed
                } catch (_: IOException) {
                    if (running) continue
                }
            }
        }
    }

    override fun close() {
        running = false
        try {
            serverSocket.close()
        } catch (_: IOException) {
            // The server is already shutting down.
        }
        try {
            acceptThread?.join(SHUTDOWN_JOIN_MILLIS)
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
        }
    }

    private fun handle(socket: Socket) {
        val reader = socket.getInputStream().bufferedReader(StandardCharsets.UTF_8)
        val writer = socket.getOutputStream().bufferedWriter(StandardCharsets.UTF_8)
        val requestLine = reader.readLine() ?: return
        val response = runCatching {
            val request = HelperJson.format.decodeFromString(HelperRequest.serializer(), requestLine)
            validate(socket, request) ?: handler(request.copy(token = null))
        }.getOrElse { failure ->
            HelperResponse(false, failure.message ?: failure::class.simpleName.orEmpty())
        }
        writer.write(HelperJson.format.encodeToString(HelperResponse.serializer(), response))
        writer.newLine()
        writer.flush()
    }

    private fun validate(socket: Socket, request: HelperRequest): HelperResponse? {
        if (!socket.inetAddress.isLoopbackAddress) {
            return HelperResponse(false, "Helper control channel accepts loopback clients only.")
        }
        if (request.protocolVersion != HelperRequest.HELPER_PROTOCOL_VERSION) {
            return HelperResponse(false, "Unsupported helper protocol version: ${request.protocolVersion}.")
        }
        if (request.token != token) {
            return HelperResponse(false, "Helper authentication failed.")
        }
        return null
    }

    companion object {
        private const val BACKLOG = 8
        private const val SHUTDOWN_JOIN_MILLIS = 1000L
        private const val TOKEN_BYTES = 32

        /** Creates a cryptographically random helper auth token for a single managed test server. */
        fun createToken(): String {
            val bytes = ByteArray(TOKEN_BYTES)
            SecureRandom().nextBytes(bytes)
            return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
        }
    }
}
