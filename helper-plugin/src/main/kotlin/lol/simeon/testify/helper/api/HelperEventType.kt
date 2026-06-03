package lol.simeon.testify.helper.api

import kotlinx.serialization.Serializable

@Serializable
public enum class HelperEventType {
    PLAYER_JOIN,
    PLAYER_QUIT,
    CHAT,
    COMMAND,
    INVENTORY_CHANGE,
    PERMISSION_CHANGE,
    BLOCK_CHANGE,
    ENTITY_INTERACT,
    PLUGIN_MESSAGE,
    PROXY_ROUTE,
    LOG,
}
