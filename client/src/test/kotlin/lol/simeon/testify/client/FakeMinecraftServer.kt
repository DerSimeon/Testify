package lol.simeon.testify.client

import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import lol.simeon.testify.core.model.ServerAddress

class FakeMinecraftServer(
    private vararg val handlers: (Socket) -> Unit,
) : AutoCloseable {
    private val serverSocket = ServerSocket(0)
    private val thread = thread(start = true, isDaemon = true, name = "fake-minecraft-server") {
        handlers.forEach { handler ->
            handler(serverSocket.accept())
        }
    }

    val address: ServerAddress = ServerAddress("127.0.0.1", serverSocket.localPort)

    override fun close() {
        serverSocket.close()
        thread.join(TimeUnit.SECONDS.toMillis(1))
    }
}
