package lol.simeon.testify.harness.artifact

import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import java.net.URI
import java.nio.charset.StandardCharsets

class FakeHttpServer : AutoCloseable {
    private val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
    private val requests = mutableListOf<Pair<String, Map<String, List<String>>>>()

    init {
        server.start()
    }

    fun uri(path: String = ""): URI = URI.create("http://127.0.0.1:${server.address.port}$path")

    fun respond(path: String, body: String, statusCode: Int = 200) {
        respondBytes(path, body.toByteArray(StandardCharsets.UTF_8), statusCode)
    }

    fun respondBytes(path: String, body: ByteArray, statusCode: Int = 200) {
        server.createContext(path) { exchange ->
            synchronized(requests) {
                requests += exchange.requestURI.path to exchange.requestHeaders.toMap()
            }
            exchange.sendResponseHeaders(statusCode, body.size.toLong())
            exchange.responseBody.use { output -> output.write(body) }
        }
    }

    fun requestCount(path: String): Int =
        synchronized(requests) { requests.count { it.first == path } }

    fun lastHeader(path: String, name: String): String? =
        synchronized(requests) {
            requests.lastOrNull { it.first == path }
                ?.second
                ?.entries
                ?.firstOrNull { it.key.equals(name, ignoreCase = true) }
                ?.value
                ?.firstOrNull()
        }

    override fun close() {
        server.stop(0)
    }
}
