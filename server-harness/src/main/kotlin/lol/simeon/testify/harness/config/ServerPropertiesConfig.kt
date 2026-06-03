package lol.simeon.testify.harness.config

public data class ServerPropertiesConfig(
    public val onlineMode: Boolean = false,
    public val eulaAccepted: Boolean = true,
    public val extraProperties: Map<String, String> = emptyMap(),
)
