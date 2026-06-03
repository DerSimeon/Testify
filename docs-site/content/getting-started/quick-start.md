# Quick Start

Add Testify to a Paper plugin project, write a normal JUnit test, and let Testify manage the server.

```kotlin
@TestifyServer(
  version = "1.21.11",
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
