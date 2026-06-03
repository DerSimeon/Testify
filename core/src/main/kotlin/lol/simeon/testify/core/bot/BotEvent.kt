package lol.simeon.testify.core.bot

import kotlinx.serialization.Serializable

@Serializable
public data class BotEvent(
    public val type: BotEventType,
    public val message: String,
    public val timestampMillis: Long = System.currentTimeMillis(),
    public val packetId: Int? = null,
)
