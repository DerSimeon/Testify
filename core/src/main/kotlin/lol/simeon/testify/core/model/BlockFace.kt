package lol.simeon.testify.core.model

import kotlinx.serialization.Serializable

@Serializable
public enum class BlockFace {
    DOWN,
    UP,
    NORTH,
    SOUTH,
    WEST,
    EAST,
}
