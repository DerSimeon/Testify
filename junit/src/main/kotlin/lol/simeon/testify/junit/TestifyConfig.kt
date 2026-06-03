package lol.simeon.testify.junit

public data class TestifyConfig(
    public val server: ServerFixtureConfig = ServerFixtureConfig(),
    public val botNamePrefix: String = "Testify",
    public val helperPluginEnabled: Boolean = true,
) {
    init {
        require(botNamePrefix.isNotBlank()) { "Bot name prefix cannot be blank." }
    }
}
