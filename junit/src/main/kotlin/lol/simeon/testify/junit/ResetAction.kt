package lol.simeon.testify.junit

/**
 * Filesystem cleanup action applied after a managed Testify server has stopped.
 */
public enum class ResetAction {
    /**
     * Deletes the primary world and the matching Bukkit nether/end world folders.
     */
    DELETE_WORLD,

    /**
     * Deletes player-specific data such as playerdata, advancements, stats, and user cache.
     */
    DELETE_PLAYER_DATA,
}
