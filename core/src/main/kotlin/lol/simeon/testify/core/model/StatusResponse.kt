package lol.simeon.testify.core.model

import kotlinx.serialization.Serializable

/**
 * Result of a Minecraft status ping.
 */
@Serializable
public data class StatusResponse(
    public val version: ServerVersion,
    public val players: PlayerSummary,
    public val description: String,
    public val favicon: String? = null,
    public val enforcesSecureChat: Boolean? = null,
    public val rawJson: String,
)
