package lol.simeon.testify.harness.config

public data class ServerNetworkConfig(
    public val host: String = "127.0.0.1",
    public val port: Int = 0,
) {
    init {
        require(host.isNotBlank()) { "Server host cannot be blank." }
        require(port in 0..MAX_PORT) { "Server port must be between 0 and $MAX_PORT." }
    }

    private companion object {
        private const val MAX_PORT = 65535
    }
}
