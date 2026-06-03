package lol.simeon.testify.helper.backend

import lol.simeon.testify.helper.api.HelperCapability
import lol.simeon.testify.helper.api.HelperEvent
import lol.simeon.testify.helper.api.HelperEventType
import lol.simeon.testify.helper.api.PlayerSnapshot

public class InMemoryHelperBackend(
    public override val capabilities: Set<HelperCapability> = HelperCapability.entries.toSet(),
) : HelperBackend {
    private val recordedEvents = mutableListOf<HelperEvent>()
    private val players = linkedMapOf<String, PlayerSnapshot>()

    public override fun record(event: HelperEvent): Unit {
        synchronized(recordedEvents) {
            recordedEvents += event
        }
    }

    public override fun events(): List<HelperEvent> =
        synchronized(recordedEvents) { recordedEvents.toList() }

    public override fun setPlayer(snapshot: PlayerSnapshot): Unit {
        synchronized(players) {
            players[snapshot.name] = snapshot
        }
    }

    public override fun player(name: String): PlayerSnapshot? =
        synchronized(players) { players[name] }

    public override fun dispatchConsoleCommand(command: String): Unit {
        require(command.isNotBlank()) { "Console command cannot be blank." }
        record(HelperEvent(HelperEventType.COMMAND, "console", command))
    }

    public override fun grantPermission(playerName: String, permission: String): Unit {
        updatePlayerPermissions(playerName) { it + permission }
    }

    public override fun revokePermission(playerName: String, permission: String): Unit {
        updatePlayerPermissions(playerName) { it - permission }
    }

    public override fun reset(): Unit {
        synchronized(recordedEvents) { recordedEvents.clear() }
        synchronized(players) { players.clear() }
    }

    private fun updatePlayerPermissions(playerName: String, update: (Set<String>) -> Set<String>) {
        synchronized(players) {
            val snapshot = players[playerName] ?: return
            players[playerName] = snapshot.copy(permissions = update(snapshot.permissions))
        }
    }
}
