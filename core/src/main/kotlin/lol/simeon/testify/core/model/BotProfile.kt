package lol.simeon.testify.core.model

import java.nio.charset.StandardCharsets
import java.util.UUID
import kotlinx.serialization.Serializable
import lol.simeon.testify.core.serialization.UuidAsStringSerializer

/**
 * Offline-mode identity used by a Testify bot.
 */
@Serializable
public data class BotProfile(
    public val name: String,
    @Serializable(with = UuidAsStringSerializer::class)
    public val uuid: UUID = offlineUuid(name),
) {
    init {
        require(name.length in 3..16) { "Bot names must be 3 to 16 characters long." }
        require(name.all { it.isLetterOrDigit() || it == '_' }) {
            "Bot names may only contain letters, digits and underscores."
        }
    }
}

/**
 * Generates the deterministic UUID used by offline-mode Minecraft servers.
 */
public fun offlineUuid(playerName: String): UUID =
    UUID.nameUUIDFromBytes("OfflinePlayer:$playerName".toByteArray(StandardCharsets.UTF_8))
