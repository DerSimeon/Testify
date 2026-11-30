# Supported Platforms

## Production

- Paper `26.3` (default)
- Paper `26.2`
- Paper `26.1.2`
- Paper `1.21.11`

## Compatibility Smoke

- Purpur `26.3`
- Purpur `26.2`
- Purpur `26.1.2`
- Purpur `1.21.11`

## Preview Or Manual

- Folia
- Velocity
- Spigot

Protocol support covers `1.21.11` (protocol 774), `26.1.1` and `26.1.2` (protocol 775), `26.2` (protocol 776), and `26.3` (protocol 777) for Testify 2.0.0.

`26.1.1` is accepted because it shares protocol 775 with `26.1.2`, but it is not CI-tested: Paper only publishes alpha builds for it and Purpur has no build. Because the default download picks the latest `STABLE` build, a managed `26.1.1` server needs an explicit `serverBuild` (for example `@TestifyServer(version = "26.1.1", serverBuild = "29")`), a local `serverJar`, or `ServerDownloadConfig(channel = "ALPHA")`.

26.x servers require Java 25. `1.21.11` runs on Java 21.

Online/Microsoft auth, RCON-only workflows, modded servers, and broad legacy version matrices are outside the 2.0.0 support promise.
