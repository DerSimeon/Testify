package lol.simeon.testify.helper.session

import java.nio.file.Files
import java.nio.file.Path
import java.time.Duration
import java.util.UUID
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import lol.simeon.testify.helper.api.HelperEvent
import lol.simeon.testify.helper.api.HelperEventType
import lol.simeon.testify.helper.api.HelperRequest
import lol.simeon.testify.helper.api.HelperRequestType
import lol.simeon.testify.helper.api.InventorySnapshot
import lol.simeon.testify.helper.api.ItemSnapshot
import lol.simeon.testify.helper.api.LocationSnapshot
import lol.simeon.testify.helper.api.PlayerSnapshot
import lol.simeon.testify.helper.api.WorldFixture
import lol.simeon.testify.helper.backend.InMemoryHelperBackend
import org.junit.jupiter.api.io.TempDir

class HelperSessionTest {
    @Test
    fun `dispatching console command records command event`() {
        val session = HelperSession(InMemoryHelperBackend())

        val response = session.dispatchConsoleCommand("testify:reset")

        assertEquals(true, response.success)
        assertEquals(HelperEventType.COMMAND, session.events().single().type)
        assertEquals("testify:reset", session.events().single().message)
    }

    @Test
    fun `stores and reads player snapshots through json requests`() {
        val session = HelperSession(InMemoryHelperBackend())
        val snapshot = PlayerSnapshot(
            uuid = UUID.randomUUID(),
            name = "Alice",
            location = LocationSnapshot("world", 1.0, 64.0, 2.0),
            permissions = setOf("example.use"),
            op = true,
        )
        val payload = HelperJson.format.encodeToString(snapshot)

        session.execute(HelperRequest(HelperRequestType.SET_PLAYER_SNAPSHOT, payload = payload))
        val response = session.execute(HelperRequest(HelperRequestType.GET_PLAYER_SNAPSHOT, subject = "Alice"))

        assertEquals(true, response.success)
        assertNotNull(response.payload)
        assertEquals(snapshot, session.player("Alice"))
    }

    @Test
    fun `records helper events from serialized payloads`() {
        val session = HelperSession(InMemoryHelperBackend())
        val event = HelperEvent(HelperEventType.CHAT, "Alice", "hello")
        val payload = HelperJson.format.encodeToString(event)

        session.execute(HelperRequest(HelperRequestType.RECORD_EVENT, payload = payload))

        assertEquals(event.copy(timestampMillis = session.events().single().timestampMillis), session.events().single())
    }

    @Test
    fun `serializes fixture snapshots with inventory items`() {
        val player = PlayerSnapshot(
            uuid = UUID.randomUUID(),
            name = "Builder",
            inventory = InventorySnapshot(
                items = mapOf(0 to ItemSnapshot("DIAMOND", 3, "Prize", listOf("Shiny"))),
            ),
        )
        val world = WorldFixture("arena", seed = 1234L, generator = "flat")

        assertEquals(player, HelperJson.format.decodeFromString(HelperJson.format.encodeToString(player)))
        assertEquals(world, HelperJson.format.decodeFromString(HelperJson.format.encodeToString(world)))
    }

    @Test
    fun `grants and revokes test permissions`() {
        val session = HelperSession(InMemoryHelperBackend())
        val snapshot = PlayerSnapshot(uuid = UUID.randomUUID(), name = "Alice")
        val payload = HelperJson.format.encodeToString(snapshot)
        session.execute(HelperRequest(HelperRequestType.SET_PLAYER_SNAPSHOT, payload = payload))

        session.grantPermission("Alice", "sample.reward")
        assertEquals(setOf("sample.reward"), session.player("Alice")?.permissions)

        session.revokePermission("Alice", "sample.reward")
        assertEquals(emptySet(), session.player("Alice")?.permissions)
    }

    @Test
    fun `creates remote session from helper port marker`(@TempDir directory: Path) {
        val local = HelperSession(InMemoryHelperBackend())
        TcpHelperServer(local::execute).use { server ->
            server.start()
            val marker = directory.resolve("plugins").resolve("TestifyHelper").resolve("helper.properties")
            Files.createDirectories(marker.parent)
            Files.writeString(
                marker,
                "protocol=${HelperRequest.HELPER_PROTOCOL_VERSION}${System.lineSeparator()}" +
                    "port=${server.port}${System.lineSeparator()}" +
                    "token=${server.token}${System.lineSeparator()}",
            )

            val remote = HelperSession.remoteFrom(directory, Duration.ofMillis(200))

            assertNotNull(remote)
            assertEquals("pong", remote.execute(HelperRequest(HelperRequestType.PING)).message)
        }
    }

    @Test
    fun `remote session follows a restarted helper`(@TempDir directory: Path) {
        val marker = directory.resolve("plugins").resolve("TestifyHelper").resolve("helper.properties")
        Files.createDirectories(marker.parent)
        val firstRun = HelperSession(InMemoryHelperBackend())
        val secondRun = HelperSession(InMemoryHelperBackend())
        TcpHelperServer(firstRun::execute).use { server ->
            server.start()
            writeMarker(marker, server)
            val remote = assertNotNull(HelperSession.remoteFrom(directory, Duration.ofMillis(200)))
            remote.dispatchConsoleCommand("first")

            TcpHelperServer(secondRun::execute).use { restarted ->
                restarted.start()
                writeMarker(marker, restarted)
                remote.dispatchConsoleCommand("second")
            }
        }

        assertEquals(listOf("first"), firstRun.events().map { it.message })
        assertEquals(listOf("second"), secondRun.events().map { it.message })
    }

    private fun writeMarker(marker: Path, server: TcpHelperServer) {
        Files.writeString(
            marker,
            "protocol=${HelperRequest.HELPER_PROTOCOL_VERSION}${System.lineSeparator()}" +
                "port=${server.port}${System.lineSeparator()}" +
                "token=${server.token}${System.lineSeparator()}",
        )
    }

    @Test
    fun `remote session discovery returns null without marker`(@TempDir directory: Path) {
        assertNull(HelperSession.remoteFrom(directory, Duration.ofMillis(1)))
    }
}
