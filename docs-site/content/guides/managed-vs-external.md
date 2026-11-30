# Managed And External Servers

Managed servers are the default and should be used for most plugin tests.

Managed mode:

- downloads or uses a configured Paper jar
- creates a managed server directory under `build/testify-server`
- installs plugin jars
- writes offline-mode server properties
- captures logs and artifacts
- stops and cleans up successful per-test directories

Per-test managed fixtures stay isolated by default. If a test fails, the server work directory is preserved under `build/testify-server` so the generated libraries, logs, worlds, and plugin data are easy to inspect and easy to remove with `./gradlew clean`.

A test can restart a managed server with `server.stop()` and `server.start()`. `start()` blocks until the server logs its `Done (...)` line again. The injected `ServerConsole` follows the restart: `send(...)` goes to the new process (and throws while the server is stopped), and `awaitLineContaining(...)` only matches lines from the current run. The injected `HelperSession` follows restarts the same way: each request reads the restarted helper's port and token.

Set `runOnce = true` on `@TestifyServer` when a class should share one server across all test methods. This is faster for expensive plugin suites, but server-side state persists between methods, so reset fixtures deliberately.

When `runOnce = true`, Testify closes tracked bots after each test and stops the shared server after the test class. Add `resetActions` to delete state only after the server process has shut down:

```kotlin
@TestifyServer(
  acceptEula = true, // you accept https://aka.ms/MinecraftEULA
  plugins = ["build/libs/plugin.jar"],
  runOnce = true,
  resetActions = [
    ResetAction.DELETE_WORLD,
    ResetAction.DELETE_PLAYER_DATA,
  ],
)
class SharedServerTest
```

`DELETE_WORLD` removes the configured `level-name` world plus the matching Bukkit nether and end folders. `DELETE_PLAYER_DATA` removes playerdata, advancements, stats, and `usercache.json`.

Reset actions are intentionally shutdown-time filesystem operations. They do not run while Paper has world files open.

External mode connects to an already-running offline-mode server and is useful for black-box validation or local debugging.
