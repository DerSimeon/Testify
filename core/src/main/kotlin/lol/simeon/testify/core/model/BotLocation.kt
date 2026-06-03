package lol.simeon.testify.core.model

import kotlinx.serialization.Serializable

/**
 * Last client-side position and orientation known by a Testify bot.
 */
@Serializable
public data class BotLocation(
    public val x: Double = 0.0,
    public val y: Double = 0.0,
    public val z: Double = 0.0,
    public val yaw: Float = 0f,
    public val pitch: Float = 0f,
    public val onGround: Boolean = true,
)
