package lol.simeon.testify.helper.session

import kotlinx.serialization.encodeToString
import lol.simeon.testify.core.annotation.TestifyPreview
import lol.simeon.testify.helper.api.HelperEvent
import lol.simeon.testify.helper.api.HelperRequest
import lol.simeon.testify.helper.api.HelperRequestType
import lol.simeon.testify.helper.api.HelperResponse
import lol.simeon.testify.helper.api.PlayerSnapshot
import lol.simeon.testify.helper.backend.HelperBackend

/**
 * Executes helper requests against an in-process backend.
 */
@OptIn(TestifyPreview::class)
internal class LocalHelperExecutor(
    private val backend: HelperBackend,
) {
    /**
     * Executes [request] and returns a serializable helper response.
     */
    fun execute(request: HelperRequest): HelperResponse =
        when (request.type) {
            HelperRequestType.PING -> HelperResponse(true, "pong")
            HelperRequestType.DISPATCH_CONSOLE_COMMAND -> dispatchCommand(request)
            HelperRequestType.RECORD_EVENT -> recordEvent(request)
            HelperRequestType.LIST_EVENTS -> listEvents()
            HelperRequestType.SET_PLAYER_SNAPSHOT -> setPlayer(request)
            HelperRequestType.GET_PLAYER_SNAPSHOT -> getPlayer(request)
            HelperRequestType.GRANT_PERMISSION -> grantPermission(request)
            HelperRequestType.REVOKE_PERMISSION -> revokePermission(request)
            HelperRequestType.RESET -> reset()
            HelperRequestType.GET_BLOCK -> getBlock(request)
            HelperRequestType.SET_BLOCK -> setBlock(request)
        }

    private fun dispatchCommand(request: HelperRequest): HelperResponse {
        backend.dispatchConsoleCommand(requirePayload(request))
        return HelperResponse(true, "Command dispatched.")
    }

    private fun recordEvent(request: HelperRequest): HelperResponse {
        val event = HelperJson.format.decodeFromString<HelperEvent>(requirePayload(request))
        backend.record(event)
        return HelperResponse(true, "Event recorded.")
    }

    private fun listEvents(): HelperResponse =
        HelperResponse(true, "Events listed.", HelperJson.format.encodeToString(backend.events()))

    private fun setPlayer(request: HelperRequest): HelperResponse {
        val snapshot = HelperJson.format.decodeFromString<PlayerSnapshot>(requirePayload(request))
        backend.setPlayer(snapshot)
        return HelperResponse(true, "Player snapshot stored.")
    }

    private fun getPlayer(request: HelperRequest): HelperResponse {
        val name = requireSubject(request)
        val snapshot = backend.player(name) ?: return HelperResponse(false, "Player '$name' was not found.")
        return HelperResponse(true, "Player snapshot found.", HelperJson.format.encodeToString(snapshot))
    }

    private fun grantPermission(request: HelperRequest): HelperResponse {
        backend.grantPermission(requireSubject(request), requirePayload(request))
        return HelperResponse(true, "Permission granted.")
    }

    private fun revokePermission(request: HelperRequest): HelperResponse {
        backend.revokePermission(requireSubject(request), requirePayload(request))
        return HelperResponse(true, "Permission revoked.")
    }

    private fun reset(): HelperResponse {
        backend.reset()
        return HelperResponse(true, "Helper state reset.")
    }

    private fun getBlock(request: HelperRequest): HelperResponse {
        val position = blockPayload(request).position
        val state = backend.blockState(request.subject, position)
            ?: return HelperResponse(false, "No block state at $position.")
        return HelperResponse(true, "Block state found.", state)
    }

    private fun setBlock(request: HelperRequest): HelperResponse {
        val payload = blockPayload(request)
        backend.setBlockState(request.subject, payload.position, requireNotNull(payload.state))
        return HelperResponse(true, "Block state set.")
    }

    private fun blockPayload(request: HelperRequest): BlockStatePayload =
        HelperJson.format.decodeFromString<BlockStatePayload>(requirePayload(request))

    private fun requirePayload(request: HelperRequest): String =
        requireNotNull(request.payload) { "Request payload is required for ${request.type}." }

    private fun requireSubject(request: HelperRequest): String =
        requireNotNull(request.subject) { "Request subject is required for ${request.type}." }
}
