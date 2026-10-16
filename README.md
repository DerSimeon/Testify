<p align="center">
  <img src="docs/readme-assets/testify-logo.svg" alt="Testify" width="520">
</p>

<p align="center">
  <a href="https://search.maven.org/artifact/lol.simeon/testify-junit"><img alt="Maven Central" src="https://img.shields.io/maven-central/v/lol.simeon/testify-junit?label=Maven%20Central"></a>
  <a href="https://github.com/DerSimeon/Testify/actions/workflows/ci.yml"><img alt="Build" src="https://github.com/DerSimeon/Testify/actions/workflows/ci.yml/badge.svg"></a>
  <a href="LICENSE"><img alt="License" src="https://img.shields.io/badge/license-Apache--2.0-blue"></a>
  <a href="https://dersimeon.github.io/Testify"><img alt="Docs" src="https://img.shields.io/badge/docs-Docus-00DC82"></a>
</p>

# Testify

Testify is a Kotlin/JVM testing toolkit for Minecraft Java plugin developers. Write ordinary JUnit tests, start isolated offline-mode Paper servers, connect protocol bots, run player commands, and assert Minecraft-visible state through optional helper-plugin fixtures.

Testify `1.2.0` production support targets Paper `26.3`, `26.2`, `26.1.2`, and `1.21.11`. `26.3` is the default version, and 26.x servers need Java 25. Purpur is compatibility-smoke supported. Folia, Velocity, and Spigot are preview or manual modes.

## Getting Started

Add Testify to your plugin test dependencies:

```kotlin
repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
}

dependencies {
    compileOnly("io.papermc.paper:paper-api:26.3.build.200-stable")
    testImplementation("lol.simeon:testify-junit:1.2.0")
}

tasks.test {
    useJUnitPlatform()
}
```

Write a normal JUnit test:

```kotlin
import kotlin.test.Test
import lol.simeon.testify.junit.TestifyContext
import lol.simeon.testify.junit.TestifyServer
import lol.simeon.testify.junit.shouldReceiveChatContaining

@TestifyServer(
    plugins = ["build/libs/my-plugin.jar"],
)
class RewardCommandTest {
    @Test
    fun `command rewards player`(context: TestifyContext) {
        val bot = context.connectBot("RewardBot")

        context.helper.grantPermission("RewardBot", "example.reward")
        bot.command("reward")

        bot.shouldReceiveChatContaining("Reward granted")
        context.assertions.playerInventoryContains("RewardBot", "DIAMOND")
    }
}
```

For local Testify development, publish the modules before running sample plugin tests:

```bash
./gradlew publishToMavenLocal
```

Real managed-server tests are opt-in so normal builds stay fast:

```bash
./gradlew test -Ptestify.realTests=true
```

## Contributing

Run the offline release gate before opening a pull request:

```bash
./gradlew check
./gradlew docs
cd docs-site
yarn install --immutable
yarn build
```

Keep public API changes intentional, update ABI dumps when needed, and preserve the one-class-per-file convention for maintainability.

## License

Testify is licensed under the [Apache License 2.0](LICENSE).
