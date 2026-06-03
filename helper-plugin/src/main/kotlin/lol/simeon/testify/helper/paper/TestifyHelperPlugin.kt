package lol.simeon.testify.helper.paper

import java.nio.file.Files
import java.util.concurrent.TimeUnit
import lol.simeon.testify.core.annotation.TestifyPreview
import lol.simeon.testify.helper.api.HelperRequest
import lol.simeon.testify.helper.api.HelperRequest.Companion.HELPER_PROTOCOL_VERSION
import lol.simeon.testify.helper.api.HelperResponse
import lol.simeon.testify.helper.session.HelperSession
import lol.simeon.testify.helper.session.TcpHelperServer
import org.bukkit.plugin.java.JavaPlugin

/**
 * Paper plugin that exposes a localhost-only Testify control channel during managed tests.
 */
@OptIn(TestifyPreview::class)
public class TestifyHelperPlugin : JavaPlugin() {
    private var controlServer: TcpHelperServer? = null
    private lateinit var helperSession: HelperSession

    public override fun onEnable(): Unit {
        helperSession = HelperSession(BukkitHelperBackend(this))
        controlServer = TcpHelperServer(::executeOnServerThread).also { server ->
            server.start()
            writePortMarker(server.port, server.token)
            logger.info("Testify helper listening on 127.0.0.1:${server.port}")
        }
    }

    public override fun onDisable(): Unit {
        controlServer?.close()
        controlServer = null
    }

    private fun executeOnServerThread(request: HelperRequest): HelperResponse =
        server.scheduler.callSyncMethod(this) {
            helperSession.execute(request)
        }.get(REQUEST_TIMEOUT_SECONDS, TimeUnit.SECONDS)

    private fun writePortMarker(port: Int, token: String) {
        val marker = dataFolder.toPath().resolve("helper.properties")
        Files.createDirectories(marker.parent)
        Files.writeString(
            marker,
            "protocol=$HELPER_PROTOCOL_VERSION${System.lineSeparator()}" +
                "port=$port${System.lineSeparator()}" +
                "token=$token${System.lineSeparator()}",
        )
    }

    private companion object {
        private const val REQUEST_TIMEOUT_SECONDS = 10L
    }
}
