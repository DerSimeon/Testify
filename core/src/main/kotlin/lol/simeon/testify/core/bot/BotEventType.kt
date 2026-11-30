package lol.simeon.testify.core.bot

import kotlinx.serialization.Serializable

@Serializable
public enum class BotEventType {
    CONNECTED,
    DISCONNECTED,
    CHAT_SENT,
    COMMAND_SENT,
    MOVEMENT_SENT,
    ACTION_SENT,
    PACKET_RECEIVED,
    CHAT_RECEIVED,
    ACTION_BAR_RECEIVED,
    TITLE_RECEIVED,
    SUBTITLE_RECEIVED,
}
