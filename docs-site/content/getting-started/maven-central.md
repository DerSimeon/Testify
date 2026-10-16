# Maven Central Setup

Testify 1.2.0 publishes stable modules under the `lol.simeon` group.

```kotlin
repositories {
  mavenCentral()
  maven("https://repo.papermc.io/repository/maven-public/")
}

dependencies {
  testImplementation("lol.simeon:testify-junit:1.2.0")
}
```

Use `testify-junit` for plugin projects. Add lower-level modules only when you are building framework integrations or protocol tooling.

For local development of Testify itself:

```bash
./gradlew publishToMavenLocal
```
