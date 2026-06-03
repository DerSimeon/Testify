# Troubleshooting

## The Server Never Becomes Ready

Check `startup-failure.txt`, `server.log`, `server-latest.log`, and `server-workdir.txt` in the test artifacts directory. Confirm the plugin jar path exists, the configured Minecraft version is supported, and a local `serverJar` is executable. If the Java process exits before readiness, Testify reports the exit code and recent stdout/stderr immediately.

If a local Paper jar from `xyz.jpenilla.run-task` fails with `NoClassDefFoundError: joptsimple/OptionException`, point `serverJar` at the jar under `run/versions/...` and keep the sibling `run/libraries` directory in place. Testify detects `org.bukkit.craftbukkit.Main` jars and launches them with the nearby library classpath instead of plain `java -jar`.

## Build Directory Growth

Managed server work directories live under `build/testify-server`. Successful per-test fixtures are cleaned automatically, failed fixtures are preserved, and `runOnce = true` deliberately keeps a shared server directory for the class. Use `./gradlew clean` to remove the whole managed-server cache when you no longer need the diagnostics.

## The Bot Disconnects Immediately

Testify 1.0 supports offline/local authentication only. Online-mode encryption requests fail with an explicit unsupported-auth error.

## Helper Fixtures Are Missing

Use managed mode with `helperPlugin = true`. The helper plugin writes a tokenized localhost marker file under the managed server work directory. If the helper jar cannot be found, use the published `testify-junit` artifact, run `publishToMavenLocal`, or set `helperPlugin = false` for pure protocol tests.

## Real Tests Do Not Run

Real managed-server tests are opt-in. Use `-Ptestify.realTests=true` or `TESTIFY_REAL_TESTS=true`.
