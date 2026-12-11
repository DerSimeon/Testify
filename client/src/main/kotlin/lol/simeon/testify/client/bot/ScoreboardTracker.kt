package lol.simeon.testify.client.bot

import java.time.Duration
import java.util.UUID
import lol.simeon.testify.core.model.MinecraftVersion
import lol.simeon.testify.protocol.codec.PacketReader
import lol.simeon.testify.protocol.registry.PlayPackets
import lol.simeon.testify.protocol.text.BinaryTagTextComponentParser
import lol.simeon.testify.protocol.transport.PacketFrame

/** The objective a player sees in the sidebar, with its lines from top to bottom. */
public data class Sidebar(
    public val title: String,
    /** Sorted like vanilla: score descending, then entry name ignoring case. */
    public val lines: List<SidebarLine>,
)

public data class SidebarLine(
    /** Score holder name, such as a player name or a plugin's `bp.0`. */
    public val entry: String,
    /** Left-hand text as vanilla draws it: team prefix + (score display name or [entry]) + team suffix. */
    public val text: String,
    public val score: Int,
    /** Right-hand text after the number format: empty for a blank format, the fixed text, or the score. */
    public val scoreText: String,
    /** True for entries starting with `#`, which the vanilla client never draws. */
    public val hiddenByClient: Boolean,
)

public data class TeamInfo(
    public val name: String,
    public val displayName: String,
    public val prefix: String,
    public val suffix: String,
    /** Lowercase color name such as `red`, or null when the team has no color. */
    public val color: String?,
    /** `always`, `never`, `hideForOtherTeams` or `hideForOwnTeam`. */
    public val nameTagVisibility: String,
    /** `always`, `never`, `pushOtherTeams` or `pushOwnTeam`. */
    public val collisionRule: String,
    public val friendlyFire: Boolean,
    public val seeFriendlyInvisibles: Boolean,
    public val members: Set<String>,
)

public data class TabList(
    public val header: String,
    public val footer: String,
    /** Listed players by profile name to the text shown: the tab display name, or team prefix + name + suffix. */
    public val entries: Map<String, String>,
)

/** Turns a score into the text drawn right of a sidebar line. */
private typealias NumberFormat = (Int) -> String

/**
 * Scoreboard, team and tab-list state rebuilt from clientbound play packets, the way the vanilla client keeps it.
 * The reader thread feeds [handle]; tests read snapshots from any thread.
 */
internal class ScoreboardTracker(
    private val version: MinecraftVersion,
    private val play: PlayPackets,
    private val selfName: String,
) {
    private class Score(val value: Int, val displayName: String?, val format: NumberFormat?)

    private class Objective(val title: String, val format: NumberFormat?) {
        val scores = HashMap<String, Score>()
    }

    private class TabEntry(var name: String? = null, var listed: Boolean = false, var displayName: String? = null)

    private val lock = Object()
    private val objectives = HashMap<String, Objective>()
    private val displaySlots = HashMap<Int, String>()
    private val teams = HashMap<String, TeamInfo>()
    private val teamByEntry = HashMap<String, String>()
    private val tabEntries = LinkedHashMap<UUID, TabEntry>()
    private var header = ""
    private var footer = ""

    /**
     * Applies [frame] if it is a scoreboard, team or tab-list packet and returns a short transcript line for it,
     * or null for any other packet. A packet that fails to decode is reported in the line, not thrown, so one odd
     * packet cannot stop the bot's reader thread.
     */
    fun handle(frame: PacketFrame): String? {
        val apply: (PacketReader) -> String = when (frame.id) {
            play.setObjectiveClientbound -> ::setObjective
            play.setDisplayObjectiveClientbound -> ::setDisplayObjective
            play.setScoreClientbound -> ::setScore
            play.resetScoreClientbound -> ::resetScore
            play.setPlayerTeamClientbound -> ::setPlayerTeam
            play.tabListClientbound -> ::setTabList
            play.playerInfoUpdateClientbound -> ::updatePlayerInfo
            play.playerInfoRemoveClientbound -> ::removePlayerInfo
            else -> return null
        }
        return synchronized(lock) {
            runCatching { apply(frame.reader()) }
                .getOrElse { "scoreboard packet ${frame.id} not decoded: ${it.message}" }
                .also { lock.notifyAll() }
        }
    }

    fun clear() {
        synchronized(lock) {
            objectives.clear()
            displaySlots.clear()
            teams.clear()
            teamByEntry.clear()
            tabEntries.clear()
            header = ""
            footer = ""
            lock.notifyAll()
        }
    }

    fun sidebar(): Sidebar? =
        synchronized(lock) {
            // Like vanilla, a colored team's own sidebar slot wins over the shared one.
            val teamSlot = teamOf(selfName)?.color?.let { TEAM_SIDEBAR_SLOT_BASE + COLORS.indexOf(it) }
            val objective = (teamSlot?.let(displaySlots::get) ?: displaySlots[SIDEBAR_SLOT])
                ?.let(objectives::get)
                ?: return null
            val lines = objective.scores.entries
                .sortedWith(
                    compareByDescending<Map.Entry<String, Score>> { it.value.value }
                        .thenBy(String.CASE_INSENSITIVE_ORDER) { it.key },
                )
                .map { (entry, score) ->
                    SidebarLine(
                        entry = entry,
                        text = formatForTeam(entry, score.displayName ?: entry),
                        score = score.value,
                        scoreText = (score.format ?: objective.format)?.invoke(score.value) ?: score.value.toString(),
                        hiddenByClient = entry.startsWith('#'),
                    )
                }
            Sidebar(objective.title, lines)
        }

    fun team(name: String): TeamInfo? = synchronized(lock) { teams[name] }

    fun teamOf(entry: String): TeamInfo? = synchronized(lock) { teamByEntry[entry]?.let(teams::get) }

    fun tabList(): TabList =
        synchronized(lock) {
            val entries = tabEntries.values
                .filter { it.listed && it.name != null }
                .associate { entry ->
                    val name = checkNotNull(entry.name)
                    name to (entry.displayName ?: formatForTeam(name, name))
                }
            TabList(header, footer, entries)
        }

    /** Waits until [predicate] accepts the [snapshot], re-checking after every handled packet. */
    fun <T> await(description: String, timeout: Duration, snapshot: () -> T, predicate: (T) -> Boolean): T {
        val deadline = System.nanoTime() + timeout.toNanos()
        synchronized(lock) {
            while (true) {
                val current = snapshot()
                if (predicate(current)) {
                    return current
                }
                val leftMillis = (deadline - System.nanoTime()) / NANOS_PER_MILLI
                check(leftMillis > 0) { "No matching $description within $timeout; last seen: $current" }
                lock.wait(leftMillis)
            }
        }
    }

    private fun formatForTeam(entry: String, text: String): String =
        teamOf(entry)?.let { it.prefix + text + it.suffix } ?: text

    private fun setObjective(reader: PacketReader): String {
        val name = reader.readString()
        val method = reader.readByte()
        if (method == OBJECTIVE_REMOVE) {
            objectives.remove(name)
            displaySlots.values.removeAll { it == name }
            return "objective remove $name"
        }
        val title = reader.readText()
        reader.readVarInt() // Render type: integer or hearts.
        val format = reader.readNumberFormat()
        val existing = objectives[name]
        objectives[name] = Objective(title, format).also { if (existing != null) it.scores += existing.scores }
        return "objective ${if (method == OBJECTIVE_CREATE) "create" else "update"} $name title=$title"
    }

    private fun setDisplayObjective(reader: PacketReader): String {
        val slot = reader.readVarInt()
        val name = reader.readString()
        // Vanilla resolves the name right away, so a slot naming an unknown objective is cleared.
        if (name in objectives) displaySlots[slot] = name else displaySlots.remove(slot)
        return "display_objective slot=$slot objective=$name"
    }

    private fun setScore(reader: PacketReader): String {
        val entry = reader.readString()
        val objective = reader.readString()
        val value = reader.readVarInt()
        val displayName = if (reader.readBoolean()) reader.readText() else null
        val format = reader.readNumberFormat()
        objectives[objective]?.scores?.put(entry, Score(value, displayName, format))
        return "score $objective $entry=$value" + displayName?.let { " display=$it" }.orEmpty()
    }

    private fun resetScore(reader: PacketReader): String {
        val entry = reader.readString()
        val objective = if (reader.readBoolean()) reader.readString() else null
        if (objective == null) {
            objectives.values.forEach { it.scores.remove(entry) }
        } else {
            objectives[objective]?.scores?.remove(entry)
        }
        return "reset_score $entry objective=${objective ?: "*"}"
    }

    private fun setPlayerTeam(reader: PacketReader): String {
        val name = reader.readString()
        return when (val method = reader.readByte()) {
            TEAM_CREATE -> {
                teams[name] = reader.readTeamParameters(name)
                addMembers(name, reader.readMembers())
                "team create $name ${teams[name]}"
            }
            TEAM_REMOVE -> {
                teams.remove(name)?.members?.forEach(teamByEntry::remove)
                "team remove $name"
            }
            TEAM_UPDATE -> {
                val parameters = reader.readTeamParameters(name)
                teams[name]?.let { teams[name] = parameters.copy(members = it.members) }
                "team update $name $parameters"
            }
            TEAM_ADD_MEMBERS -> reader.readMembers().let { addMembers(name, it); "team add $name $it" }
            TEAM_REMOVE_MEMBERS -> reader.readMembers().let { members ->
                teams[name]?.let { teams[name] = it.copy(members = it.members - members) }
                members.forEach { teamByEntry.remove(it, name) }
                "team remove_members $name $members"
            }
            else -> "team $name unknown method $method"
        }
    }

    /** An entry is in at most one team, so joining a team leaves the previous one, as vanilla does. */
    private fun addMembers(teamName: String, members: Set<String>) {
        val team = teams[teamName] ?: return
        members.forEach { member ->
            teamByEntry.put(member, teamName)?.takeIf { it != teamName }?.let { previous ->
                teams[previous]?.let { teams[previous] = it.copy(members = it.members - member) }
            }
        }
        teams[teamName] = team.copy(members = team.members + members)
    }

    private fun PacketReader.readTeamParameters(name: String): TeamInfo {
        val displayName = readText()
        // 26.2 moved prefix and suffix up, made the color optional and moved the option flags last.
        return if (version >= MinecraftVersion.V26_2) {
            val prefix = readText()
            val suffix = readText()
            val visibility = VISIBILITIES.byId(readVarInt())
            val collision = COLLISION_RULES.byId(readVarInt())
            val color = if (readBoolean()) COLORS.byId(readVarInt()) else null
            teamInfo(name, displayName, prefix, suffix, color, visibility, collision, readByte())
        } else {
            val options = readByte()
            val visibility = VISIBILITIES.byId(readVarInt())
            val collision = COLLISION_RULES.byId(readVarInt())
            // A ChatFormatting ordinal; formats past the 16 colors (such as reset) mean no color.
            val color = COLORS.getOrNull(readVarInt())
            teamInfo(name, displayName, readText(), readText(), color, visibility, collision, options)
        }
    }

    @Suppress("LongParameterList")
    private fun teamInfo(
        name: String,
        displayName: String,
        prefix: String,
        suffix: String,
        color: String?,
        visibility: String,
        collision: String,
        options: Int,
    ) = TeamInfo(
        name = name,
        displayName = displayName,
        prefix = prefix,
        suffix = suffix,
        color = color,
        nameTagVisibility = visibility,
        collisionRule = collision,
        friendlyFire = options and FRIENDLY_FIRE != 0,
        seeFriendlyInvisibles = options and SEE_FRIENDLY_INVISIBLES != 0,
        members = emptySet(),
    )

    private fun setTabList(reader: PacketReader): String {
        header = reader.readText()
        footer = reader.readText()
        return "tab_list header=$header footer=$footer"
    }

    @Suppress("CyclomaticComplexMethod")
    private fun updatePlayerInfo(reader: PacketReader): String {
        // An EnumSet of the 8 actions, sent as a one-byte bit set in declaration order.
        val actions = reader.readByte()
        val changed = List(reader.readVarInt()) {
            val entry = tabEntries.getOrPut(reader.readUuid(), ::TabEntry)
            if (actions has ADD_PLAYER) {
                entry.name = reader.readString()
                repeat(reader.readVarInt()) {
                    reader.readString()
                    reader.readString()
                    if (reader.readBoolean()) reader.readString()
                }
            }
            if (actions has INITIALIZE_CHAT && reader.readBoolean()) {
                reader.readUuid()
                reader.readLong()
                reader.readBytes(reader.readVarInt())
                reader.readBytes(reader.readVarInt())
            }
            if (actions has UPDATE_GAME_MODE) reader.readVarInt()
            if (actions has UPDATE_LISTED) entry.listed = reader.readBoolean()
            if (actions has UPDATE_LATENCY) reader.readVarInt()
            if (actions has UPDATE_DISPLAY_NAME) {
                entry.displayName = if (reader.readBoolean()) reader.readText() else null
            }
            if (actions has UPDATE_LIST_ORDER) reader.readVarInt()
            if (actions has UPDATE_HAT) reader.readBoolean()
            "${entry.name}(listed=${entry.listed} display=${entry.displayName})"
        }
        return "player_info actions=$actions $changed"
    }

    private fun removePlayerInfo(reader: PacketReader): String {
        val removed = List(reader.readVarInt()) { tabEntries.remove(reader.readUuid())?.name }
        return "player_info_remove $removed"
    }
}

private fun PacketReader.readText(): String = BinaryTagTextComponentParser.plainText(readBinaryTag())

private fun PacketReader.readMembers(): Set<String> = List(readVarInt()) { readString() }.toSet()

private fun PacketReader.readNumberFormat(): NumberFormat? {
    if (!readBoolean()) {
        return null
    }
    return when (val type = readVarInt()) {
        NUMBER_FORMAT_BLANK -> fixedFormat("")
        // Styled only colors the score; it still overrides the objective's format.
        NUMBER_FORMAT_STYLED -> readBinaryTag().let { PLAIN_SCORE }
        NUMBER_FORMAT_FIXED -> fixedFormat(readText())
        else -> error("Unknown number format type $type.")
    }
}

private fun fixedFormat(text: String): NumberFormat = { text }

private val PLAIN_SCORE: NumberFormat = { it.toString() }

/** Ids out of range fall back to the first value, like vanilla's `ByIdMap` with the ZERO strategy. */
private fun List<String>.byId(id: Int): String = getOrElse(id) { first() }

private infix fun Int.has(flag: Int): Boolean = this and flag != 0

private val COLORS = listOf(
    "black", "dark_blue", "dark_green", "dark_aqua", "dark_red", "dark_purple", "gold", "gray",
    "dark_gray", "blue", "green", "aqua", "red", "light_purple", "yellow", "white",
)
private val VISIBILITIES = listOf("always", "never", "hideForOtherTeams", "hideForOwnTeam")
private val COLLISION_RULES = listOf("always", "never", "pushOtherTeams", "pushOwnTeam")

private const val SIDEBAR_SLOT = 1
private const val TEAM_SIDEBAR_SLOT_BASE = 3
private const val OBJECTIVE_CREATE = 0
private const val OBJECTIVE_REMOVE = 1
private const val TEAM_CREATE = 0
private const val TEAM_REMOVE = 1
private const val TEAM_UPDATE = 2
private const val TEAM_ADD_MEMBERS = 3
private const val TEAM_REMOVE_MEMBERS = 4
private const val FRIENDLY_FIRE = 0x01
private const val SEE_FRIENDLY_INVISIBLES = 0x02
private const val NUMBER_FORMAT_BLANK = 0
private const val NUMBER_FORMAT_STYLED = 1
private const val NUMBER_FORMAT_FIXED = 2
private const val ADD_PLAYER = 0x01
private const val INITIALIZE_CHAT = 0x02
private const val UPDATE_GAME_MODE = 0x04
private const val UPDATE_LISTED = 0x08
private const val UPDATE_LATENCY = 0x10
private const val UPDATE_DISPLAY_NAME = 0x20
private const val UPDATE_LIST_ORDER = 0x40
private const val UPDATE_HAT = 0x80
private const val NANOS_PER_MILLI = 1_000_000L
