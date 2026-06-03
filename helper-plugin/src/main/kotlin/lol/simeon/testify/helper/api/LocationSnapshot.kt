package lol.simeon.testify.helper.api

import kotlinx.serialization.Serializable

@Serializable
public data class LocationSnapshot(
    public val world: String,
    public val x: Double,
    public val y: Double,
    public val z: Double,
    public val yaw: Float = 0f,
    public val pitch: Float = 0f,
)
