package lol.simeon.testify.core.dsl

import lol.simeon.testify.core.bot.BotController
import lol.simeon.testify.core.model.StatusResponse

public interface ScenarioContext {
    public val bot: BotController
    public val status: StatusResponse?

    public fun expect(condition: Boolean, message: String): Unit {
        if (!condition) {
            throw AssertionError(message)
        }
    }

    public fun <T> expectEquals(
        expected: T,
        actual: T,
        message: String = "Expected <$expected> but was <$actual>.",
    ): Unit {
        if (expected != actual) {
            throw AssertionError(message)
        }
    }
}
