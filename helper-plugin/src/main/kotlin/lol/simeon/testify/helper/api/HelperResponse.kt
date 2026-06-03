package lol.simeon.testify.helper.api

import kotlinx.serialization.Serializable
import lol.simeon.testify.core.annotation.TestifyPreview

/**
 * Wire response returned by the optional Testify helper plugin.
 */
@TestifyPreview
@Serializable
public data class HelperResponse(
    public val success: Boolean,
    public val message: String,
    public val payload: String? = null,
)
