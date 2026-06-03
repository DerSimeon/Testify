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

Successful per-test managed runs clean their server work directories. Failed runs preserve diagnostics under `build/testify-server` and `build/testify-artifacts` so CI failures can be inspected in Minecraft terms.

`runOnce = true` keeps one server work directory for the whole test class. Use it when startup time matters more than per-method server isolation.

Shutdown reset actions write `reset-actions.txt` with the world or player-data paths Testify deleted or skipped.
