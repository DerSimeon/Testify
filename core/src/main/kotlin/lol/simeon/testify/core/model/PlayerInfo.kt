package lol.simeon.testify.core.model

import java.util.UUID
import kotlinx.serialization.Serializable
import lol.simeon.testify.core.serialization.UuidAsStringSerializer

@Serializable
public data class PlayerInfo(
    @Serializable(with = UuidAsStringSerializer::class)
    public val uuid: UUID,
    public val name: String,
    public val latency: Int? = null,
)
