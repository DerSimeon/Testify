package lol.simeon.testify.junit

import java.time.Duration
import kotlin.math.abs
import lol.simeon.testify.core.bot.BotController
import lol.simeon.testify.core.bot.BotEventType

/**
 * Waits until this bot has received the play login packet.
 */
public fun BotController.shouldBeConnected(timeout: Duration = Duration.ofSeconds(10)): Unit {
    try {
        Await().until("bot '${profile.name}' to be connected", timeout) {
            awaitConnected(Duration.ZERO)
        }
    } catch (failure: AssertionError) {
        val diagnostic = "Connected=$isConnected. Packet counts: ${packetCounts()}. " +
            "Recent bot transcript: ${recentTranscript()}"
        throw AssertionError("${failure.message} $diagnostic", failure)
    }
}

/**
 * Waits until this bot has received chat containing [fragment].
 */
public fun BotController.shouldReceiveChatContaining(
    fragment: String,
    timeout: Duration = Duration.ofSeconds(10),
): Unit {
    try {
        Await().until("chat containing '$fragment'", timeout) {
            transcript.containsMessage(BotEventType.CHAT_RECEIVED, fragment)
        }
    } catch (failure: AssertionError) {
        val diagnostic = "Packet counts: ${packetCounts()}. Chat packet previews: ${chatPacketPreviews()}. " +
            "Recent bot transcript: ${recentTranscript()}"
        throw AssertionError("${failure.message} $diagnostic", failure)
    }
}

/**
 * Waits until this bot has received action-bar text containing [fragment].
 */
public fun BotController.shouldReceiveActionBarContaining(
    fragment: String,
    timeout: Duration = Duration.ofSeconds(10),
): Unit = shouldReceiveText(BotEventType.ACTION_BAR_RECEIVED, "action bar", fragment, timeout)

/**
 * Waits until this bot has received a title containing [fragment].
 */
public fun BotController.shouldReceiveTitleContaining(
    fragment: String,
    timeout: Duration = Duration.ofSeconds(10),
): Unit = shouldReceiveText(BotEventType.TITLE_RECEIVED, "title", fragment, timeout)

/**
 * Waits until this bot has received a subtitle containing [fragment].
 */
public fun BotController.shouldReceiveSubtitleContaining(
    fragment: String,
    timeout: Duration = Duration.ofSeconds(10),
): Unit = shouldReceiveText(BotEventType.SUBTITLE_RECEIVED, "subtitle", fragment, timeout)

private fun BotController.shouldReceiveText(type: BotEventType, label: String, fragment: String, timeout: Duration) {
    try {
        Await().until("$label containing '$fragment'", timeout) {
            transcript.containsMessage(type, fragment)
        }
    } catch (failure: AssertionError) {
        val diagnostic = "Packet counts: ${packetCounts()}. Recent bot transcript: ${recentTranscript()}"
        throw AssertionError("${failure.message} $diagnostic", failure)
    }
}

/**
 * Waits until this bot has sent [command].
 */
public fun BotController.shouldHaveSentCommand(command: String, timeout: Duration = Duration.ofSeconds(10)): Unit {
    val normalized = command.removePrefix("/")
    Await().until("command '$normalized' to be sent", timeout) {
        transcript.containsMessage(BotEventType.COMMAND_SENT, normalized)
    }
}

/**
 * Tab-completes [text] and asserts the server suggested every entry of [contains] and none of [excludes].
 *
 * Returns the suggested matches for further checks.
 */
public fun BotController.shouldTabComplete(
    text: String,
    contains: Collection<String> = emptyList(),
    excludes: Collection<String> = emptyList(),
    timeout: Duration = Duration.ofSeconds(5),
): List<String> {
    val matches = tabComplete(text, timeout)
    val missing = contains - matches.toSet()
    val unexpected = excludes.filter { it in matches }
    if (missing.isNotEmpty() || unexpected.isNotEmpty()) {
        throw AssertionError(
            "Tab completion of '$text' suggested $matches; missing $missing, unexpected $unexpected.",
        )
    }
    return matches
}

/**
 * Waits until this bot disconnects with a reason containing [fragment].
 */
public fun BotController.shouldDisconnectWith(fragment: String, timeout: Duration = Duration.ofSeconds(10)): Unit {
    try {
        Await().until("disconnect reason containing '$fragment'", timeout) {
            lastDisconnectReason?.message?.contains(fragment, ignoreCase = true) == true
        }
    } catch (failure: AssertionError) {
        val reason = lastDisconnectReason?.message ?: "<none>"
        val diagnostic = "Last disconnect reason: '$reason'. Packet counts: ${packetCounts()}. " +
            "Recent bot transcript: ${recentTranscript()}"
        throw AssertionError("${failure.message} $diagnostic", failure)
    }
}

/**
 * Waits until this bot is at the expected position within [tolerance] blocks.
 */
public fun BotController.shouldBeAt(
    x: Double,
    y: Double,
    z: Double,
    tolerance: Double = 0.01,
    timeout: Duration = Duration.ofSeconds(10),
): Unit {
    Await().until("bot to be at $x,$y,$z", timeout) {
        abs(location.x - x) <= tolerance &&
            abs(location.y - y) <= tolerance &&
            abs(location.z - z) <= tolerance
    }
}

/**
 * Waits until this bot is looking at [yaw] and [pitch] within [tolerance] degrees.
 */
public fun BotController.shouldLookAt(
    yaw: Float,
    pitch: Float,
    tolerance: Float = 0.01f,
    timeout: Duration = Duration.ofSeconds(10),
): Unit {
    Await().until("bot to look at yaw=$yaw pitch=$pitch", timeout) {
        abs(location.yaw - yaw) <= tolerance && abs(location.pitch - pitch) <= tolerance
    }
}

/**
 * Waits until this bot has selected [slot].
 */
public fun BotController.shouldHaveSelectedHotbarSlot(slot: Int, timeout: Duration = Duration.ofSeconds(10)): Unit {
    Await().until("hotbar slot $slot to be selected", timeout) {
        selectedHotbarSlot == slot
    }
}

private fun BotController.recentTranscript(): String =
    transcript.events.takeLast(RECENT_TRANSCRIPT_EVENTS).joinToString(
        separator = "; ",
        prefix = "[",
        postfix = "]",
    ) { event ->
        val packet = event.packetId?.let { " packet=$it" }.orEmpty()
        "${event.type}$packet '${event.message}'"
    }

private fun BotController.packetCounts(): String =
    transcript.events
        .mapNotNull { it.packetId }
        .groupingBy { it }
        .eachCount()
        .toSortedMap()
        .entries
        .joinToString(prefix = "[", postfix = "]") { (packet, count) -> "$packet=$count" }

private fun BotController.chatPacketPreviews(): String =
    transcript.events
        .filter { it.message.startsWith(CHAT_PACKET_PREFIX) }
        .takeLast(RECENT_CHAT_PACKET_PREVIEWS)
        .joinToString(
            separator = "; ",
            prefix = "[",
            postfix = "]",
        ) { event ->
            val packet = event.packetId?.let { " packet=$it" }.orEmpty()
            "${event.type}$packet '${event.message}'"
        }

private const val RECENT_TRANSCRIPT_EVENTS = 200
private const val RECENT_CHAT_PACKET_PREVIEWS = 10
private const val CHAT_PACKET_PREFIX = "chat packet "
