package lol.simeon.testify.helper.api

import kotlinx.serialization.Serializable

/**
 * Helper-visible inventory contents keyed by raw Bukkit inventory slot.
 */
@Serializable
public data class InventorySnapshot(
    public val items: Map<Int, ItemSnapshot> = emptyMap(),
)
