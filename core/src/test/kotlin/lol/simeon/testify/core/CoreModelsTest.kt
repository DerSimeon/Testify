package lol.simeon.testify.core

import java.nio.charset.StandardCharsets
import java.time.Duration
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import lol.simeon.testify.core.bot.BotController
import lol.simeon.testify.core.dsl.ScenarioContext
import lol.simeon.testify.core.dsl.testSuite
import lol.simeon.testify.core.model.BlockFace
import lol.simeon.testify.core.model.BotProfile
import lol.simeon.testify.core.model.Hand
import lol.simeon.testify.core.model.MinecraftVersion
import lol.simeon.testify.core.model.PlayerInfo
import lol.simeon.testify.core.model.StatusResponse
import lol.simeon.testify.core.model.offlineUuid

class CoreModelsTest {
    @Test
    fun `offline uuid matches minecraft convention`() {
        val expected = UUID.nameUUIDFromBytes("OfflinePlayer:Steve".toByteArray(StandardCharsets.UTF_8))

        assertEquals(expected, offlineUuid("Steve"))
        assertEquals(expected, BotProfile("Steve").uuid)
    }

    @Test
    fun `version parser accepts supported ids`() {
        assertEquals(MinecraftVersion.V1_21_11, MinecraftVersion.parse("1.21.11"))
        assertEquals(MinecraftVersion.V26_1_2, MinecraftVersion.parse("v26_1_2"))
        assertFailsWith<IllegalArgumentException> { MinecraftVersion.parse("1.20.1") }
    }

    @Test
    fun `scenario dsl builds executable steps`() {
        var ran = false
        val suite = testSuite("sample") {
            scenario("connects") {
                step("mark", Duration.ofSeconds(1)) {
                    ran = true
                }
            }
        }

        assertEquals("sample", suite.name)
        assertEquals("connects", suite.scenarios.single().name)
        suite.scenarios.single().steps.single().action(FakeScenarioContext)
        assertTrue(ran)
    }

    @Test
    fun `serializable models preserve uuids and enums`() {
        val player = PlayerInfo(UUID.randomUUID(), "Alex", latency = 42)

        val encodedPlayer = Json.encodeToString(player)
        val decodedPlayer = Json.decodeFromString<PlayerInfo>(encodedPlayer)

        assertEquals(player, decodedPlayer)
        assertEquals("\"MAIN\"", Json.encodeToString(Hand.MAIN))
        assertEquals(BlockFace.NORTH, Json.decodeFromString<BlockFace>("\"NORTH\""))
    }

    private object FakeScenarioContext : ScenarioContext {
        override val bot: BotController
            get() = error("Bot is not needed for this test.")
        override val status: StatusResponse? = null
    }
}
