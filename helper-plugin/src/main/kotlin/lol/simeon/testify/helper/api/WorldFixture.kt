package lol.simeon.testify.helper.api

import kotlinx.serialization.Serializable

@Serializable
public data class WorldFixture(
    public val name: String,
    public val seed: Long? = null,
    public val generator: String? = null,
)
