package lol.simeon.testify.core.model

import kotlinx.serialization.Serializable

@Serializable
public data class ServerVersion(
    public val name: String,
    public val protocol: Int,
)
