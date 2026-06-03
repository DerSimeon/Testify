package lol.simeon.testify.protocol.status

import java.util.UUID
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import lol.simeon.testify.core.model.PlayerInfo
import lol.simeon.testify.core.model.PlayerSummary
import lol.simeon.testify.core.model.ServerVersion
import lol.simeon.testify.core.model.StatusResponse

public object StatusParser {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    public fun parse(rawJson: String): StatusResponse {
        val root = json.parseToJsonElement(rawJson).jsonObject
        val version = root["version"]?.jsonObject
        val players = root["players"]?.jsonObject
        return StatusResponse(
            version = ServerVersion(
                name = version?.string("name") ?: "unknown",
                protocol = version?.int("protocol") ?: -1,
            ),
            players = PlayerSummary(
                online = players?.int("online") ?: 0,
                max = players?.int("max") ?: 0,
                sample = players?.samplePlayers().orEmpty(),
            ),
            description = root["description"]?.plainText() ?: "",
            favicon = root["favicon"]?.jsonPrimitive?.contentOrNull,
            enforcesSecureChat = root["enforcesSecureChat"]?.jsonPrimitive?.contentOrNull?.toBooleanStrictOrNull(),
            rawJson = rawJson,
        )
    }

    private fun JsonObject.samplePlayers(): List<PlayerInfo> =
        this["sample"]?.jsonArray.orEmpty().mapNotNull { element ->
            val player = element.jsonObject
            val name = player.string("name") ?: return@mapNotNull null
            val id = player.string("id") ?: return@mapNotNull null
            PlayerInfo(UUID.fromString(id), name)
        }

    private fun JsonObject.string(key: String): String? = this[key]?.jsonPrimitive?.contentOrNull

    private fun JsonObject.int(key: String): Int? = this[key]?.jsonPrimitive?.intOrNull

    private fun JsonElement.plainText(): String =
        when (this) {
            is JsonPrimitive -> contentOrNull.orEmpty()
            is JsonObject -> this["text"]?.jsonPrimitive?.contentOrNull
                ?: this["translate"]?.jsonPrimitive?.contentOrNull
                ?: toString()
            else -> toString()
        }
}
