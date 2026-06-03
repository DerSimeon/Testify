package lol.simeon.testify.harness.config

import java.net.URI

/**
 * Controls automatic server artifact downloads for managed tests.
 */
public data class ServerDownloadConfig(
    public val enabled: Boolean = true,
    public val build: String = LATEST_BUILD,
    public val channel: String = DEFAULT_CHANNEL,
    public val userAgent: String = DEFAULT_USER_AGENT,
    public val paperBaseUrl: URI = URI.create("https://fill.papermc.io"),
    public val purpurBaseUrl: URI = URI.create("https://api.purpurmc.org"),
) {
    init {
        require(build.isNotBlank()) { "Server build cannot be blank." }
        require(channel.isNotBlank()) { "Download channel cannot be blank." }
        require(userAgent.isNotBlank()) { "User-Agent cannot be blank." }
        require(!GENERIC_USER_AGENTS.any { userAgent.contains(it, ignoreCase = true) }) {
            "User-Agent must identify Testify or your project, not a generic downloader."
        }
    }

    /** True when the resolver should select the newest stable build from the platform API. */
    public val latestBuildRequested: Boolean
        get() = build.equals(LATEST_BUILD, ignoreCase = true)

    public companion object {
        public const val LATEST_BUILD: String = "latest"
        public const val DEFAULT_CHANNEL: String = "STABLE"
        public const val DEFAULT_USER_AGENT: String = "Testify/1.0.0"
        private val GENERIC_USER_AGENTS = listOf("curl", "wget")
    }
}
