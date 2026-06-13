package lol.simeon.testify.junit

import java.nio.file.Path
import java.util.UUID
import kotlin.io.path.exists
import kotlin.io.path.readLines
import kotlinx.serialization.encodeToString
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import lol.simeon.testify.client.bot.MinecraftBot
import lol.simeon.testify.core.bot.BotEventType
import lol.simeon.testify.core.model.BotProfile
import lol.simeon.testify.core.model.MinecraftVersion
import lol.simeon.testify.core.model.ServerAddress
import lol.simeon.testify.helper.api.InventorySnapshot
import lol.simeon.testify.helper.api.ItemSnapshot
import lol.simeon.testify.helper.api.LocationSnapshot
import lol.simeon.testify.helper.api.PlayerSnapshot
import lol.simeon.testify.helper.api.HelperEvent
import lol.simeon.testify.helper.api.HelperEventType
import lol.simeon.testify.helper.api.HelperRequest
import lol.simeon.testify.helper.api.HelperRequestType
import lol.simeon.testify.helper.session.HelperJson
import org.junit.jupiter.api.io.TempDir

class TestifyContextTest {
    @TempDir
    lateinit var directory: Path

    @Test
    fun `context exposes server fixtures and closes tracked bots`() {
        val server = FakeManagedServer(directory)
        val context = TestifyContext(TestifyConfig(botNamePrefix = "VeryLongPrefixName"), server)

        assertEquals(server.address, context.address)
        assertEquals(server.version, context.version)
        assertEquals(server.console, context.console)
        assertEquals(server.artifacts, context.artifacts)
        assertEquals("VeryLongPrefix01", context.bot().profile.name)
        assertEquals("NamedBot", context.withBot(name = "NamedBot", connect = false) { profile.name })
        context.helper.dispatchConsoleCommand("testify:ping")
        context.artifacts.append("context.txt", "created")

        context.close()

        assertTrue(server.stopped)
        assertTrue(directory.resolve("context.txt").exists())
        assertTrue(directory.resolve("helper-events.jsonl").readLines().single().contains("testify:ping"))
    }

    @Test
    fun `context assertions use server logs`() {
        val console = FakeServerConsole(mutableListOf("[Server] Plugin enabled"))
        val context = TestifyContext(TestifyConfig(), FakeManagedServer(directory, console))

        context.assertions.logContains("Plugin enabled")
        console.shouldLogContaining("Plugin enabled")

        assertFailsWith<AssertionError> {
            context.assertions.logContains("missing")
        }
        assertFailsWith<AssertionError> {
            console.shouldLogContaining("missing")
        }
    }

    @Test
    fun `context assertions use helper inventory snapshots`() {
        val context = TestifyContext(TestifyConfig(), FakeManagedServer(directory))
        val snapshot = PlayerSnapshot(
            uuid = UUID.randomUUID(),
            name = "Alice",
            inventory = InventorySnapshot(items = mapOf(0 to ItemSnapshot("DIAMOND", amount = 3))),
        )

        context.helper.execute(
            HelperRequest(
                HelperRequestType.SET_PLAYER_SNAPSHOT,
                payload = HelperJson.format.encodeToString(snapshot),
            ),
        )

        context.assertions.playerInventoryContains("Alice", "diamond", amount = 2)
        context.assertions.playerInventoryDoesNotContain("Alice", "EMERALD")
        assertFailsWith<AssertionError> {
            context.assertions.playerInventoryContains("Bob", "DIAMOND")
        }
        assertFailsWith<AssertionError> {
            context.assertions.playerInventoryContains("Alice", "DIAMOND", amount = 4)
        }
        assertFailsWith<AssertionError> {
            context.assertions.playerInventoryDoesNotContain("Alice", "DIAMOND")
        }
    }

    @Test
    fun `context assertions use helper permissions and locations`() {
        val context = TestifyContext(TestifyConfig(), FakeManagedServer(directory))
        val snapshot = PlayerSnapshot(
            uuid = UUID.randomUUID(),
            name = "Alice",
            location = LocationSnapshot("world", 10.0, 64.0, 10.0),
            permissions = setOf("sample.reward"),
        )

        context.helper.execute(
            HelperRequest(
                HelperRequestType.SET_PLAYER_SNAPSHOT,
                payload = HelperJson.format.encodeToString(snapshot),
            ),
        )

        context.assertions.playerHasPermission("Alice", "sample.reward")
        context.assertions.playerDoesNotHavePermission("Alice", "sample.admin")
        context.assertions.playerNearLocation("Alice", LocationSnapshot("world", 10.25, 64.0, 9.75))
        assertFailsWith<AssertionError> {
            context.assertions.playerHasPermission("Alice", "missing")
        }
        assertFailsWith<AssertionError> {
            context.assertions.playerDoesNotHavePermission("Alice", "sample.reward")
        }
        assertFailsWith<AssertionError> {
            context.assertions.playerNearLocation("Alice", LocationSnapshot("nether", 10.0, 64.0, 10.0))
        }
    }

    @Test
    fun `context assertions fail clearly when helper snapshots are missing`() {
        val context = TestifyContext(TestifyConfig(), FakeManagedServer(directory))

        assertFailsWith<AssertionError> {
            context.assertions.playerInventoryDoesNotContain("Missing", "DIAMOND")
        }
        assertFailsWith<AssertionError> {
            context.assertions.playerDoesNotHavePermission("Missing", "sample.reward")
        }
        assertFailsWith<AssertionError> {
            context.assertions.playerNearLocation("Missing", LocationSnapshot("world", 0.0, 64.0, 0.0))
        }
    }

    @Test
    fun `player visibility diagnostic summarizes helper events and bot transcript`() {
        val bot = MinecraftBot(ServerAddress("127.0.0.1"), MinecraftVersion.V1_21_11, BotProfile("SlowBot"))
        bot.transcript.record(BotEventType.PACKET_RECEIVED, "packet 42", packetId = 42)

        val diagnostic = bot.playerVisibilityDiagnostic(
            listOf(HelperEvent(HelperEventType.COMMAND, "console", "say ready")),
        )

        assertTrue(diagnostic.contains("Connected=false"))
        assertTrue(diagnostic.contains("Last disconnect='<none>'"))
        assertTrue(diagnostic.contains("COMMAND console: say ready"))
        assertTrue(diagnostic.contains("PACKET_RECEIVED packet=42 'packet 42'"))
    }
}
