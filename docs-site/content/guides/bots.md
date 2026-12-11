# Bots

Bots connect through Testify's protocol client and act like offline-mode players. Use them for player-visible behavior: joining a server, sending chat, running commands, moving, using items, interacting with blocks/entities, and observing server messages.

Most tests should create bots through `TestifyContext`:

```kotlin
val bot = context.connectBot("Alice")
```

`connectBot(...)` opens the protocol connection and, when the helper plugin is enabled, waits until the server can resolve the Bukkit player. For black-box protocol tests you can use `context.bot("Alice")`, call `bot.connect()`, then wait with `bot.shouldBeConnected()`.

Both take an optional `locale`, the client language the server sees through `Player.locale()`. It defaults to `en_us`:

```kotlin
val bot = context.connectBot("Hans", locale = "de_de")
```

## Bot Methods

Connection and state:

- `connect()` opens the socket, completes offline login, enters play state, and blocks until the play login packet is received.
- `disconnect(reason = "Test complete")` closes the connection and records a transcript disconnect event.
- `close()` closes the bot; use Kotlin `use { ... }` when you create bots directly.
- `awaitConnected(timeout = Duration.ofSeconds(10))` returns `true` when the bot reaches play state.
- `awaitDisconnect(timeout = Duration.ofSeconds(10))` waits for a server-side disconnect and returns the last reason, if any.
- `isConnected` reports the current play-state connection flag.
- `lastDisconnectReason` contains the latest structured disconnect message.
- `profile`, `address`, and `version` expose the bot identity and target server.
- `entityId` is the entity id the server assigned to the bot's player, available once connected.
- `connectedPlayers` contains players observed from status samples or tab-list packets.
- `transcript` records sent commands, sent chat, movement, actions, received chat, disconnects, and packet diagnostics.

Chat and commands:

- `chat(message)` sends a normal player chat message.
- `command(command)` sends a player command. Both `"reward"` and `"/reward"` are accepted.

Movement and view:

- `walkForward(ticks = 1)` moves along the current yaw.
- `walkBackward(ticks = 1)` moves backward from the current yaw.
- `strafeLeft(ticks = 1)` and `strafeRight(ticks = 1)` move sideways.
- `jump()` emits a simple jump movement sequence.
- `look(yaw, pitch)` rotates the bot view.
- `location` exposes the last tracked `BotLocation`.
- `setSneaking(enabled)` sends start/stop sneaking actions.

Inventory hand and interactions:

- `selectedHotbarSlot` exposes the tracked selected slot.
- `selectHotbarSlot(slot)` selects a hotbar slot from `0` to `8`.
- `useHeldItem(hand = Hand.MAIN)` uses the currently held item.
- `swing(hand = Hand.MAIN)` swings the bot's arm. 26.3 has no off-hand swing packet, so `Hand.OFF` throws there.
- `interactBlock(position, face = BlockFace.UP, hand = Hand.MAIN)` right-clicks a block face.
- `openChest(position, face = BlockFace.UP, hand = Hand.MAIN)` opens a chest-like block with the normal block interaction packet.
- `placeItemInChest(chestSlot, playerInventorySlot)` moves an item stack from a raw player inventory menu slot into a raw chest menu slot.
- `takeItemFromChest(chestSlot, playerInventorySlot)` moves an item stack from a raw chest menu slot into a raw player inventory menu slot.
- `placeBlock(position, face = BlockFace.UP, hand = Hand.MAIN)` attempts to place the currently held block against a target block face.
- `breakBlock(position, face = BlockFace.UP)` attempts to break a block by sending start and finish destroy actions.
- `interactEntity(entityId, hand = Hand.MAIN, sneaking = false)` interacts with an entity id.
- `attack(entityId)` attacks (left-clicks) an entity with the held item and swings the main hand. `attack(otherBot)` attacks another bot's player.

Block placement, breaking, chest opening, and chest item moves use vanilla server validation. The bot must be in range, in an allowed game mode, and holding the right item or tool. Use helper fixtures or console commands to set up inventory, permissions, position, or world state before the bot action.

Chest item methods use raw menu slot ids because those are what the protocol sends. For a single chest, chest slots are `0..26`, player inventory slots are `27..53`, and hotbar slots are `54..62`.

Scoreboard, teams and tab list (on `MinecraftBot`, which `context.connectBot(...)` returns):

- `sidebar()` returns what the sidebar shows: the title and lines sorted like vanilla (score descending, then entry name). Each `SidebarLine` has the `entry`, the rendered `text` (team prefix + score display name or entry + team suffix), the `score`, the `scoreText` after the number format, and `hiddenByClient` for `#` entries vanilla never draws. It is `null` when nothing is in the sidebar slot.
- `team(name)` and `teamOf(entry)` return a `TeamInfo` with prefix, suffix, color, name tag visibility, collision rule, friendly-fire flags and members.
- `tabList()` returns the header, footer, and the text shown for each listed player.
- `awaitSidebar(timeout) { ... }`, `awaitTeamOf(entry, timeout) { ... }` and `awaitTabList(timeout) { ... }` wait for these packets, which arrive asynchronously after joins and ticks. `awaitTeamOf(name) { it == null }` waits for a player to leave their team.

```kotlin
val sidebar = bot.awaitSidebar(Duration.ofSeconds(10)) { it.lines.isNotEmpty() }
assertTrue(sidebar.lines.none { it.hiddenByClient })
assertEquals("[red] ", bot.awaitTeamOf("Alice") { it?.prefix == "[red] " }?.prefix)
```

Every scoreboard, team and tab-list packet is also recorded in the transcript as `PACKET_RECEIVED` with a short description.

## Common Examples

Run a player command and assert chat:

```kotlin
@Test
fun `reward command thanks player`(context: TestifyContext) {
    val bot = context.connectBot("RewardBot")

    context.helper.grantPermission("RewardBot", "example.reward")
    bot.command("reward")

    bot.shouldHaveSentCommand("reward")
    bot.shouldReceiveChatContaining("Reward granted")
}
```

Move, rotate, and assert tracked bot state:

```kotlin
@Test
fun `bot reaches pressure plate`(context: TestifyContext) {
    val bot = context.connectBot("Mover")

    bot.look(yaw = 90f, pitch = 0f)
    bot.walkForward(ticks = 4)

    bot.shouldLookAt(yaw = 90f, pitch = 0f)
    bot.shouldBeAt(x = 0.86, y = 0.0, z = 0.0, tolerance = 0.05)
}
```

Place and break blocks after preparing inventory through server commands:

```kotlin
@Test
fun `bot can place and break a marker block`(context: TestifyContext) {
    val bot = context.connectBot("Builder")

    context.helper.dispatchConsoleCommand("give Builder minecraft:stone 1")
    bot.selectHotbarSlot(0)
    bot.placeBlock(BlockPosition(0, 64, 0), BlockFace.UP)
    bot.breakBlock(BlockPosition(0, 65, 0), BlockFace.UP)

    bot.shouldHaveSelectedHotbarSlot(0)
}
```

Move an item through a chest menu using protocol clicks:

```kotlin
@Test
fun `bot stores a diamond in a chest`(context: TestifyContext) {
    val bot = context.connectBot("Sorter")
    val chest = BlockPosition(0, 64, 0)

    context.helper.dispatchConsoleCommand("setblock 0 64 0 minecraft:chest")
    context.helper.dispatchConsoleCommand("give Sorter minecraft:diamond 1")
    context.helper.dispatchConsoleCommand("tp Sorter 0 64 2")

    bot.selectHotbarSlot(0)
    bot.openChest(chest)
    bot.placeItemInChest(chestSlot = 0, playerInventorySlot = 54)
    bot.takeItemFromChest(chestSlot = 0, playerInventorySlot = 54)
}
```

Make one bot attack another. The server applies normal reach and PvP checks, so put both bots next to each other first:

```kotlin
@Test
fun `pvp is blocked in spawn`(context: TestifyContext) {
    val attacker = context.connectBot("Attacker")
    val victim = context.connectBot("Victim")

    context.helper.dispatchConsoleCommand("tp Attacker 0 64 0")
    context.helper.dispatchConsoleCommand("tp Victim 1 64 0")
    attacker.attack(victim)

    attacker.shouldReceiveChatContaining("PvP is disabled here")
}
```

Interact with a block UI and assert server-side state with the helper plugin:

```kotlin
@Test
fun `menu gives player emerald`(context: TestifyContext) {
    val bot = context.connectBot("Shopper")

    bot.interactBlock(BlockPosition(12, 64, -3), BlockFace.NORTH)
    bot.shouldReceiveChatContaining("Purchased")

    context.assertions.playerInventoryContains("Shopper", "EMERALD")
}
```

## When To Use Helper Assertions

Protocol bots intentionally see only what the client protocol exposes. Use `context.assertions` and `context.helper` for server-side state such as inventory contents, permissions, exact Bukkit location, helper events, or console output.

A useful pattern is: make the bot perform the player action, assert the player-visible response with bot assertions, then assert authoritative server state with helper assertions.
