# Artifacts

Testify writes diagnostic artifacts under `build/testify-artifacts` by default.

Common files include:

- `server.log`
- `server-latest.log`
- `startup-failure.txt`
- `server-workdir.txt`
- `helper-events.jsonl`
- `failure.txt`
- bot transcripts and packet diagnostics where available

The files listed above, except other files you write there yourself, are deleted the first time a test JVM uses the artifact directory, so they only describe the current run. Test tasks or forks that share one artifact directory can clear each other's files; give them separate `reportDir`s if that matters.

If a test stops and starts a managed server again, `server.log` gets each run's output once, after a `--- run N started <timestamp> ---` line. `server-latest.log` is the server's `logs/latest.log` from the most recent run; earlier runs are kept as `server-latest-run1.log`, `server-latest-run2.log`, and so on.

Successful per-test managed runs clean their server work directories. Failed runs preserve diagnostics under `build/testify-server` and `build/testify-artifacts` so CI failures can be inspected in Minecraft terms.

`runOnce = true` keeps one server work directory for the whole test class. Use it when startup time matters more than per-method server isolation.

Shutdown reset actions write `reset-actions.txt` with the world or player-data paths Testify deleted or skipped.
