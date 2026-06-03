package lol.simeon.testify.protocol.text

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive

/**
 * Converts Minecraft JSON text components into plain text for assertions and diagnostics.
 */
public object TextComponentParser {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    /**
     * Parses [raw] as a Minecraft text component and returns the visible text.
     *
     * If [raw] is not JSON, it is treated as an already-plain message. Formatting, hover events,
     * and click events are intentionally ignored in this first assertion-focused parser.
     */
    public fun toPlainText(raw: String): String =
        runCatching { flatten(json.parseToJsonElement(raw)) }
            .getOrDefault(raw)
            .ifBlank { raw }

    private fun flatten(element: JsonElement): String =
        when (element) {
            is JsonPrimitive -> element.contentOrNull.orEmpty()
            is JsonArray -> element.joinToString(separator = "") { flatten(it) }
            is JsonObject -> flattenObject(element)
        }

    private fun flattenObject(component: JsonObject): String {
        val base = component["text"]?.jsonPrimitive?.contentOrNull
            ?: component["translate"]?.jsonPrimitive?.contentOrNull
            ?: component["selector"]?.jsonPrimitive?.contentOrNull
            ?: component["keybind"]?.jsonPrimitive?.contentOrNull
            ?: component["nbt"]?.jsonPrimitive?.contentOrNull
            ?: ""
        val extra = component["extra"]?.jsonArray?.joinToString(separator = "") { flatten(it) }.orEmpty()
        return base + extra
    }
}
