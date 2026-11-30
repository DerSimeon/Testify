package lol.simeon.testify.helper.api

import kotlinx.serialization.Serializable
import lol.simeon.testify.core.annotation.TestifyPreview

@TestifyPreview
@Serializable
public enum class HelperRequestType {
    PING,
    DISPATCH_CONSOLE_COMMAND,
    RECORD_EVENT,
    LIST_EVENTS,
    SET_PLAYER_SNAPSHOT,
    GET_PLAYER_SNAPSHOT,
    GRANT_PERMISSION,
    REVOKE_PERMISSION,
    RESET,
    GET_BLOCK,
    SET_BLOCK,
}
