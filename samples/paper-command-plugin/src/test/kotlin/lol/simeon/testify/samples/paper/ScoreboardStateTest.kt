package lol.simeon.testify.samples.paper

import lol.simeon.testify.junit.TestifyContext
import lol.simeon.testify.junit.TestifyServer
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.condition.EnabledIf

@TestifyServer(
    // Accepts https://aka.ms/MinecraftEULA for the managed test server.
    acceptEula = true,
    plugins = ["build/libs/paper-command-plugin.jar"],
    helperPlugin = true,
)
@EnabledIf("lol.simeon.testify.samples.paper.BotProtocolActionsTest#realTestsEnabled")
class ScoreboardStateTest {
    @Test
    fun `sidebar, teams and tab list show what a player sees`(context: TestifyContext) {
        val bot = context.connectBot("BoardBot")
        val name = bot.profile.name
        val console = context.helper::dispatchConsoleCommand

        console("scoreboard objectives add bp dummy \"Breakpoint\"")
        console("scoreboard objectives modify bp numberformat blank")
        console("scoreboard objectives setdisplay sidebar bp")
        console("scoreboard players set bp.0 bp 2")
        console("scoreboard players set bp.1 bp 1")
        console("scoreboard players set #hidden bp 3")
        console("scoreboard players display name bp.0 bp \"Kills: 3\"")

        val sidebar = bot.awaitSidebar { board -> board.lines.any { it.text == "Kills: 3" } }
        assertEquals("Breakpoint", sidebar.title)
        assertEquals(listOf("#hidden", "bp.0", "bp.1"), sidebar.lines.map { it.entry })
        assertEquals(listOf("#hidden", "Kills: 3", "bp.1"), sidebar.lines.map { it.text })
        assertEquals(listOf(true, false, false), sidebar.lines.map { it.hiddenByClient })
        assertEquals(listOf("", "", ""), sidebar.lines.map { it.scoreText })

        console("team add red")
        console("team modify red prefix \"[red] \"")
        console("team modify red color red")
        console("team join red $name")
        val team = bot.awaitTeamOf(name) { it?.prefix == "[red] " && it.color == "red" }
        assertEquals("always", team?.nameTagVisibility)

        console("team modify red nametagVisibility never")
        bot.awaitTeamOf(name) { it?.nameTagVisibility == "never" }
        console("team modify red prefix \"\"")
        bot.awaitTeamOf(name) { it?.prefix == "" }
        console("team leave $name")
        bot.awaitTeamOf(name) { it == null }

        console("team join red $name")
        console("team modify red prefix \"[red] \"")
        console("sampletab $name Welcome Footer")
        val tabList = bot.awaitTabList { it.header == "Welcome" && it.entries[name] == "[red] $name" }
        assertEquals("Footer", tabList.footer)
    }
}
