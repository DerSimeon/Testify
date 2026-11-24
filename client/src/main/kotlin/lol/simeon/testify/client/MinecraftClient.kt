package lol.simeon.testify.client

import lol.simeon.testify.client.bot.DEFAULT_LOCALE
import lol.simeon.testify.client.bot.MinecraftBot
import lol.simeon.testify.core.model.BotProfile
import lol.simeon.testify.core.model.MinecraftVersion
import lol.simeon.testify.core.model.ServerAddress
import lol.simeon.testify.core.model.StatusResponse
import lol.simeon.testify.protocol.status.StatusClient

/**
 * Factory and utility entrypoint for Minecraft protocol operations.
 */
public class MinecraftClient(
    private val statusClient: StatusClient = StatusClient(),
) {
    /** Reads server status without joining the server. */
    public fun status(
        address: ServerAddress,
        version: MinecraftVersion,
    ): StatusResponse = statusClient.ping(address, version)

    /**
     * Creates a bot for [address], [version], and [profile] that reports client [locale].
     * The bot is disconnected until `connect()` is called.
     */
    public fun bot(
        address: ServerAddress,
        version: MinecraftVersion,
        profile: BotProfile,
        locale: String = DEFAULT_LOCALE,
    ): MinecraftBot = MinecraftBot(address, version, profile, statusClient, locale)
}
