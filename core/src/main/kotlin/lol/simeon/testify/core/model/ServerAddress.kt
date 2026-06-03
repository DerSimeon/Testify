package lol.simeon.testify.core.model

import kotlinx.serialization.Serializable

@Serializable
public data class ServerAddress(
    public val host: String,
    public val port: Int = DEFAULT_PORT,
) {
    init {
        require(host.isNotBlank()) { "Server host cannot be blank." }
        require(port in 1..MAX_PORT) { "Server port must be between 1 and $MAX_PORT." }
    }

    public override fun toString(): String = "$host:$port"

    public companion object {
        public const val DEFAULT_PORT: Int = 25565
        private const val MAX_PORT = 65535
    }
}
