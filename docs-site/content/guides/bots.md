# Bots

Bots connect through Testify's protocol client and act like offline-mode players.

Stable 1.0 bot operations include:

- connect and disconnect
- send chat
- run player commands
- tracked absolute movement with server teleport acknowledgement
- sneaking and jumping
- hotbar selection
- basic item, block, and entity interactions

Use bot assertions for received chat, disconnect reasons, location, orientation, and selected hotbar slot. Use helper assertions for server-side state such as permissions and inventory.
