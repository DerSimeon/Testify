package lol.simeon.testify.harness.server

import java.net.ServerSocket

internal object PortAllocator {
    fun allocate(): Int =
        ServerSocket(0).use { socket -> socket.localPort }
}
