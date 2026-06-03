package lol.simeon.testify.suite.junit

import java.util.concurrent.atomic.AtomicInteger
import lol.simeon.testify.client.MinecraftClient
import lol.simeon.testify.client.bot.MinecraftBot
import lol.simeon.testify.core.model.BotProfile
import lol.simeon.testify.core.model.MinecraftVersion
import lol.simeon.testify.core.model.ServerAddress
import lol.simeon.testify.core.model.StatusResponse

public class TestifyContext internal constructor(
    public val config: TestifyConfig,
    private val client: MinecraftClient = MinecraftClient(),
) : AutoCloseable {
    private val botIndex = AtomicInteger(1)
    private val bots = mutableListOf<MinecraftBot>()

    public val address: ServerAddress get() = config.address
    public val version: MinecraftVersion get() = config.version

    public fun status(): StatusResponse = client.status(config.address, config.version)

    public fun bot(name: String = nextBotName()): MinecraftBot =
        client.bot(config.address, config.version, BotProfile(name)).also { bots += it }

    public fun connectedBot(name: String = nextBotName()): MinecraftBot =
        bot(name).apply { connect() }

    public fun <T> withBot(
        name: String = nextBotName(),
        connect: Boolean = true,
        block: MinecraftBot.() -> T,
    ): T {
        val created = bot(name)
        return created.use { active ->
            if (connect) {
                active.connect()
            }
            active.block()
        }
    }

    public override fun close(): Unit {
        bots.asReversed().forEach { bot ->
            runCatching { bot.close() }
        }
        bots.clear()
    }

    private fun nextBotName(): String {
        val suffix = botIndex.getAndIncrement().toString().padStart(2, '0')
        return (config.botNamePrefix.take(MAX_BOT_NAME_LENGTH - suffix.length) + suffix).padEnd(3, '0')
    }

    private companion object {
        private const val MAX_BOT_NAME_LENGTH = 16
    }
}
