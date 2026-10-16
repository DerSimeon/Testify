package lol.simeon.testify.core.model

import kotlinx.serialization.Serializable

/**
 * Minecraft protocol versions currently supported by Testify, oldest first so entries compare by release order.
 */
@Serializable
public enum class MinecraftVersion(
    public val id: String,
    public val protocolVersion: Int,
    public val requiredJava: Int,
) {
    V1_21_11("1.21.11", 774, 21),
    V26_1_1("26.1.1", 775, 25),
    V26_1_2("26.1.2", 775, 25),
    V26_2("26.2", 776, 25),
    V26_3("26.3", 777, 25),
    ;

    public companion object {
        /** Parses either a display id such as `1.21.11` or enum name such as `V1_21_11`. */
        public fun parse(value: String): MinecraftVersion =
            entries.firstOrNull { it.id == value || it.name.equals(value, ignoreCase = true) }
                ?: throw IllegalArgumentException(
                    "Unsupported Minecraft version '$value'. Supported versions: ${entries.joinToString { it.id }}",
                )
    }
}
