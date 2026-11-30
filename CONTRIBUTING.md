# Contributing

Thanks for helping make Testify better. This project follows the [Code of Conduct](CODE_OF_CONDUCT.md).

## Development

Run the standard verification suite:

```bash
./gradlew check
```

Generate API docs:

```bash
./gradlew docs
```

Build the docs site:

```bash
cd docs-site
yarn install
yarn build
```

## Pull Requests

- Keep one class per file.
- Keep public API changes intentional and documented.
- Add tests for protocol, helper, harness, or JUnit behavior you change.
- Preserve the 90% Kover line coverage gate.
- Do not broaden the supported Minecraft version matrix without updating docs and tests.

## Real Server Tests

Real managed-server tests are opt-in:

```bash
./gradlew -Ptestify.realTests=true test
```
