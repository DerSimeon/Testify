package lol.simeon.testify.junit

import java.time.Duration
import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import lol.simeon.testify.core.bot.BotEventType

class BotAssertionsTest {
    @Test
    fun `asserts sent commands from the bot transcript`() {
        val bot = FakeBot()
        bot.transcript.record(BotEventType.COMMAND_SENT, "plugins")

        bot.shouldHaveSentCommand("/plugins", Duration.ofMillis(50))
    }

    @Test
    fun `asserts received chat from the bot transcript`() {
        val bot = FakeBot()
        bot.transcript.record(BotEventType.CHAT_RECEIVED, "Reward granted to Alice")

        bot.shouldReceiveChatContaining("reward", Duration.ofMillis(50))
    }

    @Test
    fun `asserts tab completion suggestions`() {
        val bot = FakeBot().apply { suggestions = listOf("create", "remove") }

        bot.shouldTabComplete("/wayfarer ", contains = listOf("create"), excludes = listOf("reload"))
        val failure = assertFailsWith<AssertionError> {
            bot.shouldTabComplete("/wayfarer ", contains = listOf("reload"))
        }
        assertTrue(failure.message.orEmpty().contains("missing [reload]"))
    }

    @Test
    fun `asserts disconnect reason from the bot state`() {
        val bot = FakeBot()
        bot.disconnect("Server closed for restart")

        bot.shouldDisconnectWith("restart", Duration.ofMillis(50))
    }

    @Test
    fun `asserts connected bot state`() {
        val bot = FakeBot()
        bot.connect()

        bot.shouldBeConnected(Duration.ofMillis(50))
    }

    @Test
    fun `asserts location orientation and hotbar state`() {
        val bot = FakeBot()

        bot.shouldBeAt(0.0, 0.0, 0.0, timeout = Duration.ofMillis(50))
        bot.shouldLookAt(0f, 0f, timeout = Duration.ofMillis(50))
        bot.shouldHaveSelectedHotbarSlot(0, Duration.ofMillis(50))
    }

    @Test
    fun `fails when expected chat is absent`() {
        val bot = FakeBot()
        bot.transcript.record(BotEventType.PACKET_RECEIVED, "chat packet 119 bytes=08 00 07 57", 119)
        bot.transcript.record(BotEventType.PACKET_RECEIVED, "packet 81", 81)

        val failure = assertFailsWith<AssertionError> {
            bot.shouldReceiveChatContaining("missing", Duration.ofMillis(20))
        }

        assertTrue(failure.message.orEmpty().contains("119=1"))
        assertTrue(failure.message.orEmpty().contains("chat packet 119"))
    }

    @Test
    fun `fails when expected command is absent`() {
        val bot = FakeBot()

        assertFailsWith<AssertionError> {
            bot.shouldHaveSentCommand("reward", Duration.ofMillis(20))
        }
    }

    @Test
    fun `fails when expected disconnect reason is absent`() {
        val bot = FakeBot()
        bot.transcript.record(BotEventType.DISCONNECTED, "Kicked for testing", 32)

        val failure = assertFailsWith<AssertionError> {
            bot.shouldDisconnectWith("restart", Duration.ofMillis(20))
        }

        assertTrue(failure.message.orEmpty().contains("Last disconnect reason: '<none>'"))
        assertTrue(failure.message.orEmpty().contains("32=1"))
    }

    @Test
    fun `fails when bot is not connected`() {
        val bot = FakeBot()
        bot.transcript.record(BotEventType.PACKET_RECEIVED, "packet 119", 119)

        val failure = assertFailsWith<AssertionError> {
            bot.shouldBeConnected(Duration.ofMillis(20))
        }

        assertTrue(failure.message.orEmpty().contains("Connected=false"))
        assertTrue(failure.message.orEmpty().contains("119=1"))
    }

    @Test
    fun `fails when location orientation or hotbar state differ`() {
        val bot = FakeBot()

        assertFailsWith<AssertionError> {
            bot.shouldBeAt(1.0, 0.0, 0.0, timeout = Duration.ofMillis(20))
        }
        assertFailsWith<AssertionError> {
            bot.shouldLookAt(90f, 0f, timeout = Duration.ofMillis(20))
        }
        assertFailsWith<AssertionError> {
            bot.shouldHaveSelectedHotbarSlot(1, Duration.ofMillis(20))
        }
    }
}
