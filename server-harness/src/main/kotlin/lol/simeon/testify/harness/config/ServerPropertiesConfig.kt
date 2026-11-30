package lol.simeon.testify.harness.config

/**
 * Settings written into a managed server directory.
 *
 * [eulaAccepted] states that you accept the Minecraft EULA (https://aka.ms/MinecraftEULA). Managed servers
 * refuse to start until it is `true`.
 */
public data class ServerPropertiesConfig(
    public val onlineMode: Boolean = false,
    public val eulaAccepted: Boolean = false,
    public val extraProperties: Map<String, String> = emptyMap(),
)
