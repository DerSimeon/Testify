package lol.simeon.testify.helper.api

import kotlinx.serialization.Serializable
import lol.simeon.testify.core.annotation.TestifyPreview

/**
 * Wire request sent to the optional Testify helper plugin.
 */
@TestifyPreview
@Serializable
public data class HelperRequest(
    public val type: HelperRequestType,
    public val subject: String? = null,
    public val payload: String? = null,
    public val protocolVersion: Int = HELPER_PROTOCOL_VERSION,
    public val token: String? = null,
) {
    public companion object {
        public const val HELPER_PROTOCOL_VERSION: Int = 1
    }
}
