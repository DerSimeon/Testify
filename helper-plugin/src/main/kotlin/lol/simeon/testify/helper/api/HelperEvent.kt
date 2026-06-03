package lol.simeon.testify.helper.api

import kotlinx.serialization.Serializable

@Serializable
public data class HelperEvent(
    public val type: HelperEventType,
    public val subject: String,
    public val message: String,
    public val timestampMillis: Long = System.currentTimeMillis(),
    public val attributes: Map<String, String> = emptyMap(),
)
