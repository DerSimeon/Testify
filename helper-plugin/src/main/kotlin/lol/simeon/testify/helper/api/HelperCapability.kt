package lol.simeon.testify.helper.api

import kotlinx.serialization.Serializable

@Serializable
public enum class HelperCapability {
    EVENT_CAPTURE,
    INVENTORY_SNAPSHOT,
    PERMISSION_SNAPSHOT,
    CONSOLE_COMMANDS,
    WORLD_FIXTURES,
    PLUGIN_MESSAGES,
    PROXY_ROUTING,
    FOLIA_SCHEDULER,
}
