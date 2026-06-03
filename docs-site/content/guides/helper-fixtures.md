# Helper Plugin Fixtures

The helper plugin is auto-installed for managed Paper tests when `helperPlugin = true`.

It exposes a localhost-only, token-authenticated control channel scoped to the managed test server.

Use it for server-side state that the protocol bot cannot reliably inspect yet:

- permission grants and revokes
- inventory snapshots
- player location snapshots
- helper events
- console command dispatch

Pure protocol mode remains available by setting `helperPlugin = false`.
