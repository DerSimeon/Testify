package lol.simeon.testify.helper.backend

import lol.simeon.testify.helper.api.HelperCapability
import lol.simeon.testify.helper.api.HelperEvent
import lol.simeon.testify.helper.api.PlayerSnapshot

/**
 * Server-side state bridge used by Testify helper sessions.
 */
public interface HelperBackend {
    /** Capabilities supported by this backend. */
    public val capabilities: Set<HelperCapability>

    /** Records an observed helper event. */
    public fun record(event: HelperEvent): Unit

    /** Returns recorded helper events in observation order. */
    public fun events(): List<HelperEvent>

    /** Stores or replaces a player snapshot. */
    public fun setPlayer(snapshot: PlayerSnapshot): Unit

    /** Looks up a player snapshot by player name. */
    public fun player(name: String): PlayerSnapshot?

    /** Dispatches a server-console command. */
    public fun dispatchConsoleCommand(command: String): Unit

    /** Grants a permission to a player for the current test. */
    public fun grantPermission(playerName: String, permission: String): Unit

    /** Revokes a permission from a player for the current test. */
    public fun revokePermission(playerName: String, permission: String): Unit

    /** Clears test-scoped helper state. */
    public fun reset(): Unit
}
