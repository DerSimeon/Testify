# JUnit Tests

`@TestifyServer` registers the JUnit extension and describes the server fixture.

Production Paper tests usually need:

- `version = "1.21.11"`
- `plugins = ["build/libs/plugin.jar"]`
- `helperPlugin = true`

Inject `TestifyContext` into normal test methods to connect bots, run commands, inspect logs, and assert helper snapshots.

Use `helperPlugin = false` for black-box protocol tests where no server-side state is needed.

For slower integration classes, set `runOnce = true` to start one managed server for the whole test class:

```kotlin
@TestifyServer(
  version = "1.21.11",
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

`resetActions` run after the managed server shuts down, so reusable server directories can keep downloaded libraries while deleting world and player state.

Managed server JVMs use Aikar-style G1 flags by default. Tune memory with `minRam` and `maxRam`, disable the flags with `aikarFlags = false`, or append custom JVM settings with `javaArgs`.

Bots expose explicit connection state:

```kotlin
val bot = ctx.bot("Alice")
bot.connect()
bot.awaitConnected()
bot.shouldBeConnected()
```

`connect()` blocks until the bot receives the play login packet. `ctx.connectBot(...)` goes one step further for managed helper-plugin tests and waits until Bukkit can resolve the player by name, which avoids races with immediate console commands.
