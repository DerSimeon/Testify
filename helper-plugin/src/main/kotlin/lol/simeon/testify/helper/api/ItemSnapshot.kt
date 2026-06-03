package lol.simeon.testify.helper.api

import kotlinx.serialization.Serializable

/**
 * Serializable description of an item stack observed by the helper plugin.
 */
@Serializable
public data class ItemSnapshot(
    public val material: String,
    public val amount: Int,
    public val displayName: String? = null,
    public val lore: List<String> = emptyList(),
)
