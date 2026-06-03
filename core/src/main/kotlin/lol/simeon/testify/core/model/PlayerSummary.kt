package lol.simeon.testify.core.model

import kotlinx.serialization.Serializable

@Serializable
public data class PlayerSummary(
    public val online: Int,
    public val max: Int,
    public val sample: List<PlayerInfo> = emptyList(),
)
