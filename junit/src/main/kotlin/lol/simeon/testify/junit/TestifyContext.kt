package lol.simeon.testify.junit

import java.time.Duration
import java.util.concurrent.atomic.AtomicInteger
import lol.simeon.testify.client.MinecraftClient
import lol.simeon.testify.client.bot.DEFAULT_LOCALE
import lol.simeon.testify.client.bot.MinecraftBot
import lol.simeon.testify.core.model.BotProfile
import lol.simeon.testify.core.model.MinecraftVersion
import lol.simeon.testify.core.model.ServerAddress
import lol.simeon.testify.core.model.StatusResponse
import lol.simeon.testify.harness.artifact.TestArtifacts
import lol.simeon.testify.harness.console.ServerConsole
import lol.simeon.testify.harness.lifecycle.ServerLifecycle
import lol.simeon.testify.harness.server.ManagedServer
import lol.simeon.testify.helper.api.HelperEvent
import lol.simeon.testify.helper.backend.InMemoryHelperBackend
import lol.simeon.testify.helper.session.HelperJson
import lol.simeon.testify.helper.session.HelperSession

/**
 * Per-test entrypoint for Testify JUnit tests.
 */
public class TestifyContext(
    public val config: TestifyConfig,
    public val server: ManagedServer,
    private val client: MinecraftClient = MinecraftClient(),
) : AutoCloseable {
    private val botIndex = AtomicInteger(1)
    private val bots = mutableListOf<MinecraftBot>()

    public val address: ServerAddress get() = server.address
    public val version: MinecraftVersion get() = server.version
    public val console: ServerConsole get() = server.console
    public val artifacts: TestArtifacts get() = server.artifacts
    public val await: Await = Await()
    public val assertions: TestifyAssertions = TestifyAssertions(this)

    /**
     * Helper session for the managed server. Like [console], it follows restarts: after `server.stop()` and
     * `server.start()`, requests go to the restarted helper plugin.
     */
    public val helper: HelperSession = createHelperSession()

    /** Reads the current server status through the protocol client. */
    public fun status(): StatusResponse = client.status(address, version)

    /** Creates a bot without connecting it. [locale] is the client locale the server sees, e.g. `de_de`. */
    public fun bot(name: String = nextBotName(), locale: String = DEFAULT_LOCALE): MinecraftBot =
        client.bot(address, version, BotProfile(name), locale).also { bots += it }

    /** Creates and connects a bot. [locale] is the client locale the server sees, e.g. `de_de`. */
    public fun connectBot(name: String = nextBotName(), locale: String = DEFAULT_LOCALE): MinecraftBot =
        bot(name, locale).apply {
            connect()
            awaitServerVisiblePlayer(this)
        }

    /** Alias for [connectBot] for tests that read more fluently with noun-style setup. */
    public fun connectedBot(name: String = nextBotName()): MinecraftBot =
        connectBot(name)

    /** Creates a bot, optionally connects it, runs [block], and closes the bot. */
    public fun <T> withBot(name: String = nextBotName(), connect: Boolean = true, block: MinecraftBot.() -> T): T {
        val created = bot(name)
        return created.use { active ->
            if (connect) {
                active.connect()
            }
            active.block()
        }
    }

    /** Closes all tracked bots and stops the managed server. */
    public override fun close(): Unit {
        closeTestResources(stopServer = true)
    }

    internal fun closeTestResources(stopServer: Boolean): Unit {
        writeHelperEvents()
        bots.asReversed().forEach { bot ->
            runCatching { bot.close() }
        }
        bots.clear()
        if (stopServer) {
            server.close()
        }
    }

    private fun writeHelperEvents() {
        runCatching {
            helper.events().forEach { event ->
                val encodedEvent = HelperJson.format.encodeToString(
                    HelperEvent.serializer(),
                    event,
                )
                artifacts.append(HELPER_EVENTS_ARTIFACT, encodedEvent)
            }
        }
    }

    private fun createHelperSession(): HelperSession {
        val workDirectory = server.workDirectory
        if (config.helperPluginEnabled && config.server.lifecycle == ServerLifecycle.MANAGED && workDirectory != null) {
            return requireNotNull(HelperSession.remoteFrom(workDirectory)) {
                "The Testify helper plugin did not expose its localhost control port."
            }
        }
        return HelperSession(InMemoryHelperBackend())
    }

    private fun awaitServerVisiblePlayer(bot: MinecraftBot) {
        if (config.server.lifecycle != ServerLifecycle.MANAGED ||
            !config.helperPluginEnabled ||
            server.workDirectory == null
        ) {
            return
        }
        val name = bot.profile.name
        try {
            await.until("player '$name' to be online on the managed server", PLAYER_READY_TIMEOUT) {
                helper.player(name) != null
            }
        } catch (failure: AssertionError) {
            val helperEvents = runCatching { helper.events() }.getOrDefault(emptyList())
            throw AssertionError("${failure.message} ${bot.playerVisibilityDiagnostic(helperEvents)}", failure)
        }
    }

    private fun nextBotName(): String {
        val suffix = botIndex.getAndIncrement().toString().padStart(2, '0')
        return (config.botNamePrefix.take(MAX_BOT_NAME_LENGTH - suffix.length) + suffix).padEnd(3, '0')
    }

    private companion object {
        private const val MAX_BOT_NAME_LENGTH = 16
        private const val HELPER_EVENTS_ARTIFACT = "helper-events.jsonl"
        private val PLAYER_READY_TIMEOUT: Duration = Duration.ofSeconds(30)
    }
}

internal fun MinecraftBot.playerVisibilityDiagnostic(helperEvents: List<HelperEvent> = emptyList()): String {
    val recentEvents = helperEvents.takeLast(RECENT_HELPER_EVENTS).joinToString(
        separator = "; ",
        prefix = "[",
        postfix = "]",
    ) { event -> "${event.type} ${event.subject}: ${event.message}" }
    val transcript = transcript.events.takeLast(RECENT_BOT_EVENTS).joinToString(
        separator = "; ",
        prefix = "[",
        postfix = "]",
    ) { event ->
        val packet = event.packetId?.let { " packet=$it" }.orEmpty()
        "${event.type}$packet '${event.message}'"
    }
    return "Connected=$isConnected. Last disconnect='${lastDisconnectReason?.message ?: "<none>"}'. " +
        "Recent helper events=$recentEvents. Recent bot transcript=$transcript."
}

private const val RECENT_HELPER_EVENTS = 25
private const val RECENT_BOT_EVENTS = 50
