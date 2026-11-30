# Quick Start

Add Testify to a Paper plugin project, write a normal JUnit test, and let Testify manage the server.

```kotlin
@TestifyServer(
  acceptEula = true, // you accept https://aka.ms/MinecraftEULA
  plugins = ["build/libs/my-plugin.jar"],
  helperPlugin = true,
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

Managed tests run in offline mode and isolate each test by default.

## Minecraft EULA

Managed servers need the [Minecraft EULA](https://aka.ms/MinecraftEULA) to be accepted, and Testify does not accept it for you. If you accept it, set `acceptEula = true` on `@TestifyServer`, pass `--accept-eula` to the CLI, or use `ServerPropertiesConfig(eulaAccepted = true)` with the harness API. Otherwise the server does not start. Releases up to `1.5.0` accepted it automatically and have no `acceptEula` option.
