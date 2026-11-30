package lol.simeon.testify.helper.session

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import lol.simeon.testify.core.model.BlockPosition
import lol.simeon.testify.helper.backend.InMemoryHelperBackend

class HelperBlockStateTest {
    private val position = BlockPosition(1, 64, -3)

    @Test
    fun `block states round trip over tcp`() {
        val local = HelperSession(InMemoryHelperBackend())
        TcpHelperServer(local::execute).use { server ->
            server.start()
            val remote = HelperSession.remote("127.0.0.1", server.port, server.token)

            remote.setBlock(position, "minecraft:oak_stairs[facing=east]")
            remote.setBlock(position, "minecraft:stone", world = "arena")

            assertEquals("minecraft:oak_stairs[facing=east]", remote.getBlock(position))
            assertEquals("minecraft:stone", remote.getBlock(position, world = "arena"))
        }
    }

    @Test
    fun `failed block requests throw instead of passing silently`() {
        val session = HelperSession(InMemoryHelperBackend())
        TcpHelperServer(session::execute).use { server ->
            server.start()
            val remote = HelperSession.remote("127.0.0.1", server.port, server.token)

            assertFailsWith<IllegalStateException> { remote.setBlock(position, "") }
            assertFailsWith<IllegalStateException> { remote.getBlock(BlockPosition(0, 0, 0)) }
        }
    }
}
