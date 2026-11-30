# Testify Samples

Only `paper-command-plugin` is a buildable project; the other directories hold example test sources that are not compiled.

These sample projects show the intended JUnit-first developer experience. They are standalone on purpose: real plugin projects bring their own Paper, Purpur, Folia, or Velocity build setup and server artifact choices.

Before running a sample, publish Testify locally from the repository root:

```bash
./gradlew publishToMavenLocal
```

Then run the Paper command sample:

```bash
./gradlew -p samples/paper-command-plugin testClasses
./gradlew -p samples/paper-command-plugin test -Ptestify.realTests=true
```

The real test starts managed Paper `26.3` (the default version; override it with `-Ptestify.version=1.21.11`), installs the sample plugin plus the Testify helper plugin, connects a bot, runs `/reward`, checks chat, and verifies the inventory through the helper channel.

## Sample Status

- `paper-command-plugin`: production sample.
- `permissions-plugin`: assertion shape example; test source only, not built by CI.
- `inventory-gui-plugin`: preview until full inventory/window protocol support lands.
- `folia-safe-plugin`: preview Folia scheduler shape.
- `velocity-proxy-plugin`: preview Velocity topology shape.
