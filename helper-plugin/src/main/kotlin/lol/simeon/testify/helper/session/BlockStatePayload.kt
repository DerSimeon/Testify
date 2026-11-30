package lol.simeon.testify.helper.session

import kotlinx.serialization.Serializable
import lol.simeon.testify.core.model.BlockPosition

@Serializable
internal data class BlockStatePayload(
    val position: BlockPosition,
    val state: String? = null,
)
