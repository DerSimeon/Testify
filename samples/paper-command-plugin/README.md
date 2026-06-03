# Paper Command Plugin Sample

This is a small Kotlin Paper plugin used as a real Testify onboarding sample. The plugin registers `/reward`; players with `testify.reward` receive a diamond and a success chat message, while players without the permission receive a denial message.

## Run

From the Testify repository root:

```bash
./gradlew publishToMavenLocal
./gradlew -p samples/paper-command-plugin testClasses
./gradlew -p samples/paper-command-plugin test -Ptestify.realTests=true
```

The real tests are skipped unless `-Ptestify.realTests=true` or `TESTIFY_REAL_TESTS=true` is set.
