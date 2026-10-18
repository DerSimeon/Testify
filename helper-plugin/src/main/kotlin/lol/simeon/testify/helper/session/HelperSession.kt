package lol.simeon.testify.helper.session

import java.nio.file.Files
import java.nio.file.Path
import java.time.Duration
import java.util.Properties
import lol.simeon.testify.core.annotation.TestifyPreview
import lol.simeon.testify.helper.api.HelperEvent
import lol.simeon.testify.helper.api.HelperRequest
import lol.simeon.testify.helper.api.HelperRequestType
import lol.simeon.testify.helper.api.HelperResponse
import lol.simeon.testify.helper.api.PlayerSnapshot
import lol.simeon.testify.helper.backend.HelperBackend

/**
 * Client-facing helper session for server-side fixtures and observations.
 */
@OptIn(TestifyPreview::class)
public class HelperSession private constructor(
    private val executor: (HelperRequest) -> HelperResponse,
) {
    /**
     * Creates an in-process helper session backed by [backend].
     */
    public constructor(backend: HelperBackend) : this(LocalHelperExecutor(backend)::execute)

    /**
     * Sends a raw helper [request] and returns the structured response.
     */
    @TestifyPreview
    public fun execute(request: HelperRequest): HelperResponse = executor(request)

    /**
     * Dispatches a server console command through the helper backend.
     */
    public fun dispatchConsoleCommand(command: String): HelperResponse =
        execute(HelperRequest(HelperRequestType.DISPATCH_CONSOLE_COMMAND, payload = command))

    /**
     * Grants [permission] to [playerName] for the current test.
     */
    public fun grantPermission(playerName: String, permission: String): HelperResponse =
        execute(HelperRequest(HelperRequestType.GRANT_PERMISSION, subject = playerName, payload = permission))

    /**
     * Revokes [permission] from [playerName] for the current test.
     */
    public fun revokePermission(playerName: String, permission: String): HelperResponse =
        execute(HelperRequest(HelperRequestType.REVOKE_PERMISSION, subject = playerName, payload = permission))

    /**
     * Returns all helper events recorded so far.
     */
    public fun events(): List<HelperEvent> =
        decodePayload(execute(HelperRequest(HelperRequestType.LIST_EVENTS)))

    /**
     * Returns the latest server-side snapshot for [name], or `null` if no snapshot is available.
     */
    public fun player(name: String): PlayerSnapshot? {
        val response = execute(HelperRequest(HelperRequestType.GET_PLAYER_SNAPSHOT, subject = name))
        return response.payload?.let { HelperJson.format.decodeFromString<PlayerSnapshot>(it) }
    }

    private inline fun <reified T> decodePayload(response: HelperResponse): T =
        HelperJson.format.decodeFromString(requireNotNull(response.payload) { response.message })

    public companion object {
        /**
         * Creates a remote helper session connected to a helper plugin on [host]:[port].
         */
        public fun remote(host: String, port: Int, token: String): HelperSession =
            HelperSession(TcpHelperClient(host, port, token)::execute)

        /**
         * Waits for the helper plugin port file inside [workDirectory] and returns a remote session, or `null` if
         * it does not appear within [timeout].
         *
         * The session re-reads the port file on every request, so it follows server restarts: after a restart it
         * talks to the new helper port and token, waiting up to [timeout] for the restarted helper to write them.
         */
        public fun remoteFrom(workDirectory: Path, timeout: Duration = Duration.ofSeconds(10)): HelperSession? {
            val marker = workDirectory.resolve("plugins").resolve("TestifyHelper").resolve("helper.properties")
            awaitMarker(marker, timeout) ?: return null
            return HelperSession { request ->
                val metadata = checkNotNull(awaitMarker(marker, timeout)) {
                    "The Testify helper plugin is not running: no control port in $marker."
                }
                TcpHelperClient("127.0.0.1", metadata.port, metadata.token).execute(request)
            }
        }

        private fun awaitMarker(marker: Path, timeout: Duration): HelperControlMetadata? {
            val deadline = System.nanoTime() + timeout.toNanos()
            while (true) {
                readMarker(marker)?.let { return it }
                if (System.nanoTime() >= deadline) {
                    return null
                }
                Thread.sleep(50)
            }
        }

        private fun readMarker(marker: Path): HelperControlMetadata? {
            if (Files.notExists(marker)) {
                return null
            }
            return Files.newInputStream(marker).use { input ->
                val properties = Properties().apply { load(input) }
                val protocol = properties.getProperty("protocol")?.toIntOrNull()
                val port = properties.getProperty("port")?.toIntOrNull()
                val token = properties.getProperty("token")
                if (protocol == HelperRequest.HELPER_PROTOCOL_VERSION && port != null && !token.isNullOrBlank()) {
                    HelperControlMetadata(port, token)
                } else {
                    null
                }
            }
        }
    }
}

private data class HelperControlMetadata(
    val port: Int,
    val token: String,
)
