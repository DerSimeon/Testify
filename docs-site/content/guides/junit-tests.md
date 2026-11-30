# JUnit Tests

`@TestifyServer` registers the JUnit extension and describes the server fixture.

Production Paper tests usually need:

- `plugins = ["build/libs/plugin.jar"]`
- `helperPlugin = true`

`version` defaults to `26.3`. Set it only to pin another supported version.

Inject `TestifyContext` into normal test methods to connect bots, run commands, inspect logs, and assert helper snapshots.

Use `helperPlugin = false` for black-box protocol tests where no server-side state is needed.

For slower integration classes, set `runOnce = true` to start one managed server for the whole test class:

```kotlin
@TestifyServer(
  acceptEula = true, // you accept https://aka.ms/MinecraftEULA
  plugins = ["build/libs/plugin.jar"],
  runOnce = true,
  resetActions = [
    ResetAction.DELETE_WORLD,
    ResetAction.DELETE_PLAYER_DATA,
  ],
  maxRam = "2G",
)
class PluginFlowTest
```

## Overriding The Server Version

The `testify.version` JVM system property overrides the `@TestifyServer(version = ...)` value, so one test suite can run against several Minecraft versions. Forward a Gradle property to the test JVM only when it is set:

```kotlin
tasks.test {
  providers.gradleProperty("testify.version").orNull?.let { systemProperty("testify.version", it) }
}
```

Then pick the version per run:

```bash
./gradlew test -Ptestify.version=1.21.11
```

`resetActions` run after the managed server shuts down, so reusable server directories can keep downloaded libraries while deleting world and player state.

Each start replaces the plugin jars in `plugins/` with the configured ones but keeps plugin data folders such as `plugins/MyPlugin/`. Set `wipePluginData = true` to delete the whole `plugins/` directory on every start instead.

Work directories of failed runs are kept, so their world and plugin data are still there next time. Set `cleanStart = true` to delete them before the server first starts (downloaded `libraries`, `cache`, and `versions` stay), and `files` to copy fixture directories into the server directory:

```kotlin
@TestifyServer(
  acceptEula = true, // you accept https://aka.ms/MinecraftEULA
  plugins = ["build/libs/plugin.jar"],
  cleanStart = true,
  files = ["src/test/resources/server"], // e.g. src/test/resources/server/plugins/MyPlugin/config.yml
)
```

Both apply once per server instance, so `server.stop()` followed by `server.start()` keeps everything. With a custom `workDir`, `cleanStart` only deletes a directory Testify created itself.

The server runs on the same Java installation as the tests; set `javaExecutable` to use another. Readiness is awaited for 60 seconds. Raise it with `startupTimeoutSeconds`, or with the `testify.startupTimeout` system property (seconds) on slow CI runners, forwarded like `testify.version` above.

## Console Commands And Blocks

`console.send(...)` returns immediately. `console.sendAndAwait(...)` returns once the server has processed the command; work the command schedules for later is not covered.

```kotlin
context.console.sendAndAwait("time set day")

val position = BlockPosition(0, 64, 0)
context.helper.setBlock(position, "minecraft:oak_stairs[facing=east]")
assertTrue(context.helper.getBlock(position).startsWith("minecraft:oak_stairs"))
```

Block helpers need the helper plugin and use the main world unless you pass `world`.

Managed servers generate a normal world with a random seed, so terrain differs on every run. Tests that place blocks or spawn entities at fixed coordinates are more reliable in a flat world. Pass extra `server.properties` entries as `key=value` strings; they override Testify's defaults:

```kotlin
@TestifyServer(
  acceptEula = true, // you accept https://aka.ms/MinecraftEULA
  plugins = ["build/libs/plugin.jar"],
  serverProperties = ["level-type=minecraft:flat"],
)
```

Managed server JVMs use Aikar-style G1 flags by default. Tune memory with `minRam` and `maxRam`, disable the flags with `aikarFlags = false`, or append custom JVM settings with `javaArgs`.

Bots expose explicit connection state:

```kotlin
val bot = ctx.bot("Alice")
bot.connect()
bot.awaitConnected()
bot.shouldBeConnected()
```

`connect()` blocks until the bot receives the play login packet. `ctx.connectBot(...)` goes one step further for managed helper-plugin tests and waits until Bukkit can resolve the player by name, which avoids races with immediate console commands.
## Assertion Examples

Bot assertions wait until the condition is true or the timeout expires. They add transcript and packet diagnostics to common failures.

```kotlin
bot.shouldBeConnected()
bot.shouldHaveSentCommand("reward")
bot.shouldReceiveChatContaining("Reward granted")
bot.shouldReceiveActionBarContaining("Mana: 20")
bot.shouldReceiveTitleContaining("Round 1")
bot.shouldReceiveSubtitleContaining("Fight")
bot.shouldDisconnectWith("restart")
bot.shouldBeAt(x = 10.0, y = 64.0, z = -5.0, tolerance = 0.25)
bot.shouldLookAt(yaw = 180f, pitch = 15f)
bot.shouldHaveSelectedHotbarSlot(2)
```

Helper assertions inspect authoritative server-side snapshots. Use them when the protocol bot cannot directly observe the state you care about.

```kotlin
context.assertions.playerInventoryContains("RewardBot", "DIAMOND")
context.assertions.playerHasPermission("RewardBot", "example.reward")
context.assertions.logContains("Enabled ExamplePlugin")
```

Plain Kotlin/JUnit assertions are still useful around Testify state:

```kotlin
assertTrue(bot.isConnected)
assertEquals("RewardBot", bot.profile.name)
assertTrue(bot.transcript.containsMessage(BotEventType.CHAT_RECEIVED, "Reward"))
```

For reliable integration tests, prefer one user-visible assertion and one server-state assertion per behavior. For example, after `bot.command("reward")`, assert chat with `bot.shouldReceiveChatContaining(...)` and inventory with `context.assertions.playerInventoryContains(...)`.
