package lol.simeon.testify.core.model

import kotlinx.serialization.Serializable

@Serializable
public data class DisconnectReason(
    public val message: String,
    public val raw: String = message,
)
