package lol.simeon.testify.client

import java.time.Duration
import java.util.UUID
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import lol.simeon.testify.client.bot.ScoreboardTracker
import lol.simeon.testify.client.bot.SidebarLine
import lol.simeon.testify.client.bot.TabList
import lol.simeon.testify.core.model.MinecraftVersion
import lol.simeon.testify.protocol.codec.PacketWriter
import lol.simeon.testify.protocol.registry.PlayPackets
import lol.simeon.testify.protocol.transport.PacketFrame

class ScoreboardTrackerTest {
    private val version = MinecraftVersion.V26_1_1
    private val play = PlayPackets.forVersion(version)
    private val tracker = ScoreboardTracker(version, play, "Alice")

    @Test
    fun `objective create update and remove drive the sidebar`() {
        assertNull(tracker.sidebar())
        tracker.feed(play.setObjectiveClientbound) { objective("bp", 0, "Breakpoint") }
        assertNull(tracker.sidebar(), "an objective outside the sidebar slot is not shown")

        tracker.feed(play.setDisplayObjectiveClientbound) { displayObjective(SIDEBAR, "bp") }
        tracker.feed(play.setScoreClientbound) { score("bp.0", "bp", 1) }
        tracker.feed(play.setObjectiveClientbound) { objective("bp", 2, "Renamed") }

        val sidebar = assertNotNull(tracker.sidebar())
        assertEquals("Renamed", sidebar.title)
        assertEquals(listOf("bp.0"), sidebar.lines.map { it.entry }, "an update keeps the scores")

        tracker.feed(play.setObjectiveClientbound) {
            writeString("bp")
            writeByte(1)
        }
        assertNull(tracker.sidebar())
        tracker.feed(play.setObjectiveClientbound) { objective("bp", 0, "Again") }
        assertNull(tracker.sidebar(), "removing an objective clears its display slot")
    }

    @Test
    fun `sidebar lines sort like vanilla and render display names, hidden entries and number formats`() {
        tracker.feed(play.setObjectiveClientbound) { objective("bp", 0, "Breakpoint", numberFormat = BLANK) }
        tracker.feed(play.setDisplayObjectiveClientbound) { displayObjective(SIDEBAR, "bp") }
        tracker.feed(play.setScoreClientbound) { score("bp.1", "bp", 5, displayName = "Kills: 3") }
        tracker.feed(play.setScoreClientbound) { score("bp.0", "bp", 5) }
        tracker.feed(play.setScoreClientbound) { score("#hidden", "bp", 9) }
        tracker.feed(play.setScoreClientbound) { score("Zed", "bp", 7, numberFormat = FIXED to "top") }
        tracker.feed(play.setScoreClientbound) { score("unknown", "missing", 1) }

        assertEquals(
            listOf(
                SidebarLine("#hidden", "#hidden", 9, "", hiddenByClient = true),
                SidebarLine("Zed", "Zed", 7, "top", hiddenByClient = false),
                SidebarLine("bp.0", "bp.0", 5, "", hiddenByClient = false),
                SidebarLine("bp.1", "Kills: 3", 5, "", hiddenByClient = false),
            ),
            assertNotNull(tracker.sidebar()).lines,
        )
    }

    @Test
    fun `score reset removes one objective's score or every score of the entry`() {
        tracker.feed(play.setObjectiveClientbound) { objective("a", 0, "A") }
        tracker.feed(play.setObjectiveClientbound) { objective("b", 0, "B") }
        tracker.feed(play.setDisplayObjectiveClientbound) { displayObjective(SIDEBAR, "a") }
        listOf("a", "b").forEach { objective ->
            tracker.feed(play.setScoreClientbound) { score("x", objective, 1) }
            tracker.feed(play.setScoreClientbound) { score("y", objective, 2) }
        }

        tracker.feed(play.resetScoreClientbound) {
            writeString("y")
            writeBoolean(true)
            writeString("a")
        }
        assertEquals(listOf("x"), assertNotNull(tracker.sidebar()).lines.map { it.entry })

        tracker.feed(play.setDisplayObjectiveClientbound) { displayObjective(SIDEBAR, "b") }
        assertEquals(listOf("y", "x"), assertNotNull(tracker.sidebar()).lines.map { it.entry })
        tracker.feed(play.resetScoreClientbound) {
            writeString("y")
            writeBoolean(false)
        }
        assertEquals(listOf("x"), assertNotNull(tracker.sidebar()).lines.map { it.entry })
    }

    @Test
    fun `teams before 26_2 decode create, update, member changes and removal`() {
        tracker.feed(play.setPlayerTeamClientbound) {
            writeString("red")
            writeByte(0)
            legacyTeamParameters(prefix = "[red] ", color = RED, visibility = 0, options = 0x03)
            members("Alice", "bp.0")
        }
        val team = assertNotNull(tracker.teamOf("Alice"))
        assertEquals("[red] ", team.prefix)
        assertEquals("red", team.color)
        assertEquals("always", team.nameTagVisibility)
        assertTrue(team.friendlyFire && team.seeFriendlyInvisibles)
        assertEquals(setOf("Alice", "bp.0"), team.members)

        tracker.feed(play.setPlayerTeamClientbound) {
            writeString("red")
            writeByte(2)
            legacyTeamParameters(prefix = "", color = RESET, visibility = 1, options = 0)
        }
        val updated = assertNotNull(tracker.team("red"))
        assertEquals("", updated.prefix)
        assertNull(updated.color)
        assertEquals("never", updated.nameTagVisibility)
        assertEquals(setOf("Alice", "bp.0"), updated.members, "an update keeps the members")

        tracker.feed(play.setPlayerTeamClientbound) {
            writeString("red")
            writeByte(4)
            members("bp.0")
        }
        assertNull(tracker.teamOf("bp.0"))
        tracker.feed(play.setPlayerTeamClientbound) {
            writeString("red")
            writeByte(3)
            members("Bob")
        }
        assertEquals(setOf("Alice", "Bob"), assertNotNull(tracker.team("red")).members)

        tracker.feed(play.setPlayerTeamClientbound) {
            writeString("red")
            writeByte(1)
        }
        assertNull(tracker.team("red"))
        assertNull(tracker.teamOf("Alice"))
    }

    @Test
    fun `teams from 26_2 use the reordered parameters and an optional color`() {
        val newPlay = PlayPackets.forVersion(MinecraftVersion.V26_3)
        val newTracker = ScoreboardTracker(MinecraftVersion.V26_3, newPlay, "Alice")
        newTracker.feed(newPlay.setPlayerTeamClientbound) {
            writeString("blue")
            writeByte(0)
            writeText("Blue team")
            writeText("[blue] ")
            writeCompoundText(" *")
            writeVarInt(3)
            writeVarInt(2)
            writeBoolean(true)
            writeVarInt(9)
            writeByte(0x01)
            members("Alice")
        }
        val team = assertNotNull(newTracker.teamOf("Alice"))
        assertEquals("Blue team", team.displayName)
        assertEquals("[blue] ", team.prefix)
        assertEquals(" *", team.suffix)
        assertEquals("blue", team.color)
        assertEquals("hideForOwnTeam", team.nameTagVisibility)
        assertEquals("pushOtherTeams", team.collisionRule)
        assertTrue(team.friendlyFire)

        newTracker.feed(newPlay.setPlayerTeamClientbound) {
            writeString("blue")
            writeByte(2)
            repeat(3) { writeText("") }
            writeVarInt(0)
            writeVarInt(0)
            writeBoolean(false)
            writeByte(0)
        }
        assertNull(assertNotNull(newTracker.team("blue")).color)
    }

    @Test
    fun `joining a team leaves the previous one and team prefixes decorate sidebar lines`() {
        listOf("one", "two").forEach { name ->
            tracker.feed(play.setPlayerTeamClientbound) {
                writeString(name)
                writeByte(0)
                legacyTeamParameters(prefix = "[$name] ", color = RESET)
                members()
            }
        }
        tracker.feed(play.setPlayerTeamClientbound) {
            writeString("one")
            writeByte(3)
            members("Bob")
        }
        tracker.feed(play.setPlayerTeamClientbound) {
            writeString("two")
            writeByte(3)
            members("Bob")
        }
        assertEquals(emptySet(), assertNotNull(tracker.team("one")).members)
        assertEquals("two", tracker.teamOf("Bob")?.name)

        tracker.feed(play.setObjectiveClientbound) { objective("kills", 0, "Kills") }
        tracker.feed(play.setDisplayObjectiveClientbound) { displayObjective(SIDEBAR, "kills") }
        tracker.feed(play.setScoreClientbound) { score("Bob", "kills", 3) }
        assertEquals("[two] Bob", assertNotNull(tracker.sidebar()).lines.single().text)
    }

    @Test
    fun `a colored team's sidebar slot replaces the shared sidebar for its members`() {
        tracker.feed(play.setObjectiveClientbound) { objective("all", 0, "Everyone") }
        tracker.feed(play.setObjectiveClientbound) { objective("reds", 0, "Red team") }
        tracker.feed(play.setDisplayObjectiveClientbound) { displayObjective(SIDEBAR, "all") }
        tracker.feed(play.setDisplayObjectiveClientbound) { displayObjective(TEAM_SIDEBAR_BASE + RED, "reds") }
        assertEquals("Everyone", tracker.sidebar()?.title)

        tracker.feed(play.setPlayerTeamClientbound) {
            writeString("red")
            writeByte(0)
            legacyTeamParameters(prefix = "", color = RED)
            members("Alice")
        }
        assertEquals("Red team", tracker.sidebar()?.title)
    }

    @Test
    fun `tab list tracks header, footer, listed players and display names`() {
        val alice = UUID.randomUUID()
        val bob = UUID.randomUUID()
        tracker.feed(play.tabListClientbound) {
            writeText("Welcome")
            writeCompoundText("Have fun")
        }
        tracker.feed(play.playerInfoUpdateClientbound) {
            writeByte(ADD_PLAYER or INITIALIZE_CHAT or UPDATE_GAME_MODE or UPDATE_LISTED or UPDATE_LATENCY)
            writeVarInt(2)
            listOf(alice to "Alice", bob to "Bob").forEach { (uuid, name) ->
                writeUuid(uuid)
                writeString(name)
                writeVarInt(1)
                writeString("textures")
                writeString("value")
                writeBoolean(true)
                writeString("signature")
                writeBoolean(false)
                writeVarInt(0)
                writeBoolean(true)
                writeVarInt(42)
            }
        }
        tracker.feed(play.setPlayerTeamClientbound) {
            writeString("red")
            writeByte(0)
            legacyTeamParameters(prefix = "[red] ", color = RED)
            members("Bob")
        }
        assertEquals(TabList("Welcome", "Have fun", mapOf("Alice" to "Alice", "Bob" to "[red] Bob")), tracker.tabList())

        tracker.feed(play.playerInfoUpdateClientbound) {
            writeByte(UPDATE_DISPLAY_NAME or UPDATE_LIST_ORDER or UPDATE_HAT)
            writeVarInt(1)
            writeUuid(alice)
            writeBoolean(true)
            writeText("[Admin] Alice")
            writeVarInt(5)
            writeBoolean(true)
        }
        assertEquals("[Admin] Alice", tracker.tabList().entries["Alice"])

        tracker.feed(play.playerInfoUpdateClientbound) {
            writeByte(UPDATE_LISTED)
            writeVarInt(1)
            writeUuid(bob)
            writeBoolean(false)
        }
        tracker.feed(play.playerInfoRemoveClientbound) {
            writeVarInt(1)
            writeUuid(alice)
        }
        assertEquals(emptyMap(), tracker.tabList().entries)
    }

    @Test
    fun `await wakes on the next packet and times out with the last snapshot`() {
        tracker.feed(play.setObjectiveClientbound) { objective("bp", 0, "Breakpoint") }
        thread {
            Thread.sleep(100)
            tracker.feed(play.setDisplayObjectiveClientbound) { displayObjective(SIDEBAR, "bp") }
        }
        val sidebar = tracker.await("sidebar", Duration.ofSeconds(5), tracker::sidebar) { it != null }
        assertEquals("Breakpoint", sidebar?.title)

        val failure = assertFailsWith<IllegalStateException> {
            tracker.await("sidebar", Duration.ofMillis(50), tracker::sidebar) { it?.title == "never" }
        }
        assertTrue("Breakpoint" in failure.message.orEmpty())
    }

    @Test
    fun `other packets are ignored and broken ones are reported instead of thrown`() {
        assertNull(tracker.handle(PacketFrame(play.keepAliveClientbound, ByteArray(8))))
        val line = tracker.handle(PacketFrame(play.setScoreClientbound, byteArrayOf(5)))
        assertTrue(line.orEmpty().startsWith("scoreboard packet"), line)
    }

    private fun ScoreboardTracker.feed(id: Int, block: PacketWriter.() -> Unit) {
        assertNotNull(handle(PacketFrame(id, PacketWriter().apply(block).toByteArray())))
    }

    private fun PacketWriter.objective(name: String, method: Int, title: String, numberFormat: Int? = null) {
        writeString(name)
        writeByte(method)
        writeText(title)
        writeVarInt(0)
        writeBoolean(numberFormat != null)
        numberFormat?.let(::writeVarInt)
    }

    private fun PacketWriter.displayObjective(slot: Int, objective: String) {
        writeVarInt(slot)
        writeString(objective)
    }

    private fun PacketWriter.score(
        entry: String,
        objective: String,
        value: Int,
        displayName: String? = null,
        numberFormat: Pair<Int, String>? = null,
    ) {
        writeString(entry)
        writeString(objective)
        writeVarInt(value)
        writeBoolean(displayName != null)
        displayName?.let { writeText(it) }
        writeBoolean(numberFormat != null)
        numberFormat?.let { (type, text) ->
            writeVarInt(type)
            writeText(text)
        }
    }

    private fun PacketWriter.legacyTeamParameters(prefix: String, color: Int, visibility: Int = 0, options: Int = 0) {
        writeText("Display")
        writeByte(options)
        writeVarInt(visibility)
        writeVarInt(0)
        writeVarInt(color)
        writeText(prefix)
        writeText("")
    }

    private fun PacketWriter.members(vararg names: String) {
        writeVarInt(names.size)
        names.forEach { writeString(it) }
    }

    /** A plain text component as a network string tag. */
    private fun PacketWriter.writeText(text: String) {
        writeByte(STRING_TAG)
        writeTagString(text)
    }

    /** `{"text": text}` as a network compound tag. */
    private fun PacketWriter.writeCompoundText(text: String) {
        writeByte(COMPOUND_TAG)
        writeByte(STRING_TAG)
        writeTagString("text")
        writeTagString(text)
        writeByte(END_TAG)
    }

    private fun PacketWriter.writeTagString(value: String) {
        val bytes = value.toByteArray()
        writeShort(bytes.size)
        writeBytes(bytes)
    }

    private companion object {
        const val SIDEBAR = 1
        const val TEAM_SIDEBAR_BASE = 3
        const val RED = 12
        const val RESET = 21
        const val BLANK = 0
        const val FIXED = 2
        const val ADD_PLAYER = 0x01
        const val INITIALIZE_CHAT = 0x02
        const val UPDATE_GAME_MODE = 0x04
        const val UPDATE_LISTED = 0x08
        const val UPDATE_LATENCY = 0x10
        const val UPDATE_DISPLAY_NAME = 0x20
        const val UPDATE_LIST_ORDER = 0x40
        const val UPDATE_HAT = 0x80
        const val END_TAG = 0
        const val STRING_TAG = 8
        const val COMPOUND_TAG = 10
    }
}
