# Changelog

All notable changes to Testify are documented here.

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
