package lol.simeon.testify.core.model

import kotlinx.serialization.Serializable

@Serializable
public data class BlockPosition(
    public val x: Int,
    public val y: Int,
    public val z: Int,
)
