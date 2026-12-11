# Changelog

All notable changes to Testify are documented here.

## Unreleased

- Added scoreboard, team and tab-list tracking to `MinecraftBot`: `sidebar()`, `team(name)`, `teamOf(entry)`, `tabList()` and the `awaitSidebar`, `awaitTeamOf` and `awaitTabList` helpers. Each of these packets is recorded in the transcript as `PACKET_RECEIVED`. Breaking for binary callers: `PlayPackets` gained seven constructor parameters.

## 2.1.0 - 2026-11-30

- Added action-bar, title, and subtitle decoding (`ACTION_BAR_RECEIVED`, `TITLE_RECEIVED`, `SUBTITLE_RECEIVED`) and the `shouldReceiveActionBarContaining`, `shouldReceiveTitleContaining`, and `shouldReceiveSubtitleContaining` assertions. Behaviour change: overlay system chat is now recorded as action bar, not as chat. Breaking for binary callers: `PlayPackets` gained three constructor parameters.
- Changed the default server Java from `java` on `PATH` to the JVM running the tests. Override with `@TestifyServer(javaExecutable = ...)`.
- Added `ServerConsole.sendAndAwait(command)`.
- Added `HelperSession.getBlock(...)` and `setBlock(...)`.
- Added `cleanStart` and `files` to reset server state and copy fixtures before the first start.
- Fixed `failure.txt` and other diagnostic files accumulating across test runs.
- Added `startupTimeoutSeconds` and the `testify.startupTimeout` system property.
- Breaking for binary callers: `ServerFixtureConfig` and `ServerArtifactsConfig` gained constructor parameters.

## 2.0.0 - 2026-11-30

- Breaking: Testify no longer accepts the Minecraft EULA for you. Managed servers refuse to start until you set `@TestifyServer(acceptEula = true)`, pass `--accept-eula` to the CLI, or set `ServerPropertiesConfig(eulaAccepted = true)`, which now defaults to `false`. `ServerFixtureConfig` gained an `acceptEula` constructor parameter.
- Fixed a bot being moved back when it moved right after a death respawn or cross-world teleport, seen on `1.21.11`. The bot now sends player-loaded only after the chunk it stands in has arrived. Breaking for binary callers: `PlayPackets` gained a `levelChunkClientbound` constructor parameter.

## 1.5.0 - 2026-11-24

- Added `BotController.attack(entityId)` and `attack(otherBot)`, which attack an entity or another bot's player like a left click, followed by a main-hand swing. Before 26.1 this sends the `interact` packet's attack action; from 26.1 it sends the dedicated `attack` packet. Added `BotController.entityId`, read from the play login packet. Breaking for implementers: `BotController` gained `entityId` and `attack`. `PlayPackets` gained an optional `attackServerbound` parameter.
- Added a client `locale` option to `MinecraftBot`, `MinecraftClient.bot(...)`, and `TestifyContext.bot(...)`/`connectBot(...)`, so plugins see it through `Player.locale()`. It defaults to `en_us`, which bots always sent before.

## 1.4.0 - 2026-10-18

- Fixed the server ignoring a bot's movement for 60 ticks after a death respawn or cross-world teleport. The bot now handles the respawn packet and sends player-loaded again after acknowledging the position sync that follows it, recording `respawn dimension=<key>` and `player_loaded` in the transcript. Breaking for binary callers: `PlayPackets` gained a `respawnClientbound` constructor parameter.
- Fixed bot movement clearing sneaking: player-input packets now always carry the held sneak flag, so `setSneaking(true)` survives `walkForward`, strafing and `jump` until `setSneaking(false)`.

## 1.3.0 - 2026-10-18

- Added `BotController.tabComplete(text)`, which asks the server for command suggestions like pressing Tab and returns the matches, plus the `shouldTabComplete(text, contains, excludes)` bot assertion. Breaking for implementers: `BotController` gained `tabComplete`, and `PlayPackets` gained `commandSuggestionServerbound` and `commandSuggestionsClientbound`.
- Added `BotController.swing(hand = Hand.MAIN)`, which makes the server fire `PlayerAnimationEvent`. On 26.3 it sends the hand-less `punch` packet, so `Hand.OFF` is rejected there. Breaking for binary callers: `PlayPackets` gained a `swingServerbound` constructor parameter.
- Fixed managed server restarts deleting plugin data folders: `start()` now only replaces the plugin jars in `plugins/` and removes the stale `TestifyHelper/helper.properties` marker. Set `@TestifyServer(wipePluginData = true)`, `ServerArtifactsConfig.wipePluginData`, or `--wipe-plugin-data` to get the old behaviour back.
- Fixed `ManagedServer.start()` after `stop()` returning before the restarted server was ready, and `console.awaitLineContaining(...)` matching lines from the previous run. It now only matches the current run; `console.lines()` still returns every run.
- Fixed an injected `ServerConsole` writing to the dead process after a restart. `ManagedServer.console` is now one instance per server that follows restarts, and `send(...)` throws `IllegalStateException` while the server is stopped. The injected `HelperSession` (and any session from `HelperSession.remoteFrom(...)`) follows restarts too: it re-reads the helper's port file on each request.
- Fixed server logs being copied to artifacts only for the first run. `server.log` now gets each run once, after a `--- run N started <timestamp> ---` marker; `server-latest.log` is the most recent run's `latest.log`, and earlier runs are kept as `server-latest-run<N>.log`.

## 1.2.0 - 2026-10-17

- Added support for Minecraft 26.1.1, 26.2, and 26.3 alongside 1.21.11 and 26.1.2.
- Fixed 26.1.2 play packet IDs, which previously reused the 1.21.11 IDs.
- Changed the default server version to 26.3.
- Breaking: removed `ConfigurationPackets.SELECT_KNOWN_PACKS_CLIENTBOUND`; use `ConfigurationPackets.selectKnownPacksClientbound(version)`, since the id moves to `0x0F` in 26.3.
- Added packet-ID snapshot tests generated from each server jar's data-generator `packets.json` report.
- Updated `ServerboundInteract` for the 26.1 layout (hand, location, sneaking; no action type) and `ServerboundAcceptTeleportation` for the 26.3 position and rotation fields.
- Added the `testify.version` system property to override `@TestifyServer(version = ...)`.
- Run the real Paper sample tests in CI as a matrix over 1.21.11, 26.1.2, 26.2, and 26.3.
- Managed servers now write `white-list=false`; 26.x servers enable the whitelist by default and kicked every bot.
- Default managed work directories are now `build/testify-server/<version>/...`, so switching versions no longer reuses a world an older server cannot load.
- Added `@TestifyServer(serverProperties = ["key=value"])` for extra `server.properties` entries, such as `level-type=minecraft:flat`. Breaking for binary callers: `ServerFixtureConfig` gained a `serverProperties` constructor parameter.
- Fixed bots being disconnected with `Frame length cannot be zero`: the reader thread's keep-alive and teleport replies could interleave with action packets on the socket.
- Fixed `useHeldItem` sending yaw and pitch `0`, which made the server turn the bot before ray-tracing the use.
- Added a `realTests` task to the Paper sample that runs every supported version in parallel.

## 1.1.2 - 2026-06-19

- Corrected Paper 1.21.11 serverbound play packet IDs for real bot movement, block, item, chest, and entity interaction packets.
- Added dogfood coverage that validates bot actions through a sample Paper plugin observing real server events and state changes.
- Added chest open/place/take bot helpers backed by container click packets.

## 1.1.0 - 2026-06-18

- Add bot block placement and block breaking methods backed by play-state packets.
- Add client protocol tests for placement and destroy-block packet emission.
- Expand bot and assertion docs with method references and copyable examples.

## 1.0.0 - 2026-06-01

- Stabilize the published Testify module set under SemVer.
- Add managed Paper testing with protocol bots and helper-plugin fixtures.
- Add Maven Central release metadata and signing-ready publishing.
- Add Docus guide docs and Dokka API docs.
- Add CI workflows for offline checks, real server smoke tests, and release publishing.
- Promote bot movement to tracked absolute position and rotation state with teleport acknowledgement.
- Add startup-timeout diagnostics for managed servers using local `serverJar` or downloads.
