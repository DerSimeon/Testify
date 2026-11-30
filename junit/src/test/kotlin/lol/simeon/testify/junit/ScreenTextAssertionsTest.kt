package lol.simeon.testify.junit

import java.time.Duration
import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import lol.simeon.testify.core.bot.BotEventType

class ScreenTextAssertionsTest {
    private val short = Duration.ofMillis(50)

    @Test
    fun `asserts action bar title and subtitle text`() {
        val bot = FakeBot()
        bot.transcript.record(BotEventType.ACTION_BAR_RECEIVED, "Mana: 20")
        bot.transcript.record(BotEventType.TITLE_RECEIVED, "Round 1")
        bot.transcript.record(BotEventType.SUBTITLE_RECEIVED, "Fight!")

        bot.shouldReceiveActionBarContaining("mana", short)
        bot.shouldReceiveTitleContaining("round", short)
        bot.shouldReceiveSubtitleContaining("fight", short)
    }

    @Test
    fun `failure lists what did arrive`() {
        val bot = FakeBot()
        bot.transcript.record(BotEventType.TITLE_RECEIVED, "Round 1")

        val failure = assertFailsWith<AssertionError> { bot.shouldReceiveActionBarContaining("Round", short) }

        assertTrue("action bar containing 'Round'" in failure.message.orEmpty(), failure.message)
        assertTrue("TITLE_RECEIVED" in failure.message.orEmpty(), failure.message)
    }
}
