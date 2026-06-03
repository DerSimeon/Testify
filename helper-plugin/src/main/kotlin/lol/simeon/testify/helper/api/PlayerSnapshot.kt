package lol.simeon.testify.helper.api

import java.util.UUID
import kotlinx.serialization.Serializable
import lol.simeon.testify.core.serialization.UuidAsStringSerializer

/**
 * Server-side player state exposed by the helper plugin for assertions and fixtures.
 */
@Serializable
public data class PlayerSnapshot(
    @Serializable(with = UuidAsStringSerializer::class)
    public val uuid: UUID,
    public val name: String,
    public val location: LocationSnapshot? = null,
    public val inventory: InventorySnapshot = InventorySnapshot(),
    public val permissions: Set<String> = emptySet(),
    public val op: Boolean = false,
)
