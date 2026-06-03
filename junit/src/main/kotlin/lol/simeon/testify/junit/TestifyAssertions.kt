package lol.simeon.testify.junit

import java.time.Duration
import lol.simeon.testify.helper.api.LocationSnapshot

/**
 * High-level assertions for Minecraft plugin tests.
 */
public class TestifyAssertions(
    private val context: TestifyContext,
) {
    /**
     * Waits until the server status sample contains [name].
     */
    public fun playerObserved(name: String, timeout: Duration = Duration.ofSeconds(10)): Unit {
        context.await.until("player '$name' to appear in observed player list", timeout) {
            context.status().players.sample.any { it.name == name }
        }
    }

    /**
     * Waits until the server log contains [fragment].
     */
    public fun logContains(fragment: String, timeout: Duration = Duration.ofSeconds(10)): Unit {
        val line = context.console.awaitLineContaining(fragment, timeout)
        if (line == null) {
            throw AssertionError("Expected server log to contain '$fragment'.")
        }
    }

    /**
     * Waits until [playerName]'s helper-provided inventory contains at least [amount] of [material].
     */
    public fun playerInventoryContains(
        playerName: String,
        material: String,
        amount: Int = 1,
        timeout: Duration = Duration.ofSeconds(10),
    ): Unit {
        context.await.untilAsserted("$playerName inventory to contain $amount $material", timeout) {
            val snapshot = context.helper.player(playerName)
                ?: throw AssertionError("No helper snapshot exists for player '$playerName'.")
            val actual = snapshot.inventory.items.values
                .filter { it.material.equals(material, ignoreCase = true) }
                .sumOf { it.amount }
            if (actual < amount) {
                throw AssertionError("Expected $playerName to have at least $amount $material but found $actual.")
            }
        }
    }

    /**
     * Asserts that [playerName]'s helper-provided inventory does not currently contain [material].
     */
    public fun playerInventoryDoesNotContain(playerName: String, material: String): Unit {
        val snapshot = context.helper.player(playerName)
            ?: throw AssertionError("No helper snapshot exists for player '$playerName'.")
        val actual = snapshot.inventory.items.values
            .filter { it.material.equals(material, ignoreCase = true) }
            .sumOf { it.amount }
        if (actual > 0) {
            throw AssertionError("Expected $playerName to have no $material but found $actual.")
        }
    }

    /**
     * Waits until [playerName] has [permission] in the helper-provided player snapshot.
     */
    public fun playerHasPermission(
        playerName: String,
        permission: String,
        timeout: Duration = Duration.ofSeconds(10),
    ): Unit {
        context.await.untilAsserted("$playerName to have permission $permission", timeout) {
            val snapshot = context.helper.player(playerName)
                ?: throw AssertionError("No helper snapshot exists for player '$playerName'.")
            if (permission !in snapshot.permissions) {
                throw AssertionError("Expected $playerName to have permission '$permission'.")
            }
        }
    }

    /**
     * Asserts that [playerName] does not currently have [permission].
     */
    public fun playerDoesNotHavePermission(playerName: String, permission: String): Unit {
        val snapshot = context.helper.player(playerName)
            ?: throw AssertionError("No helper snapshot exists for player '$playerName'.")
        if (permission in snapshot.permissions) {
            throw AssertionError("Expected $playerName not to have permission '$permission'.")
        }
    }

    /**
     * Waits until [playerName] is within [tolerance] blocks of [location].
     */
    public fun playerNearLocation(
        playerName: String,
        location: LocationSnapshot,
        tolerance: Double = 0.5,
        timeout: Duration = Duration.ofSeconds(10),
    ): Unit {
        context.await.untilAsserted("$playerName near $location", timeout) {
            val actual = context.helper.player(playerName)?.location
                ?: throw AssertionError("No helper snapshot exists for player '$playerName'.")
            if (!actual.isNear(location, tolerance)) {
                throw AssertionError("Expected $playerName near $location but was at $actual.")
            }
        }
    }

    private fun LocationSnapshot.isNear(expected: LocationSnapshot, tolerance: Double): Boolean =
        world == expected.world &&
            kotlin.math.abs(x - expected.x) <= tolerance &&
            kotlin.math.abs(y - expected.y) <= tolerance &&
            kotlin.math.abs(z - expected.z) <= tolerance
}
