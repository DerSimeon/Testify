package lol.simeon.testify.core.bot

/**
 * Thread-safe record of what a bot sent, received, and observed during a test.
 */
public class BotTranscript {
    private val recordedEvents = mutableListOf<BotEvent>()

    /** Snapshot of currently recorded events in chronological order. */
    public val events: List<BotEvent>
        get() = synchronized(recordedEvents) { recordedEvents.toList() }

    /** Appends a pre-built [event]. */
    public fun record(event: BotEvent): Unit {
        synchronized(recordedEvents) {
            recordedEvents += event
        }
    }

    /** Appends an event from its primary fields. */
    public fun record(type: BotEventType, message: String, packetId: Int? = null): Unit {
        record(BotEvent(type = type, message = message, packetId = packetId))
    }

    /** Returns event messages of [type]. */
    public fun messages(type: BotEventType): List<String> =
        events.filter { it.type == type }.map { it.message }

    /** Returns true when any message of [type] contains [fragment]. */
    public fun containsMessage(type: BotEventType, fragment: String, ignoreCase: Boolean = true): Boolean =
        messages(type).any { it.contains(fragment, ignoreCase) }
}
