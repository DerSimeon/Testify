package lol.simeon.testify.junit

import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.exists
import kotlin.io.path.readLines
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.junit.jupiter.api.io.TempDir

class ResetActionExecutorTest {
    @TempDir
    lateinit var directory: Path

    @Test
    fun `delete world removes bukkit world directories after shutdown`() {
        val workDirectory = directory.resolve("server")
        workDirectory.createDirectories()
        workDirectory.resolve("server.properties").writeText("level-name=test-world\n")
        workDirectory.resolve("test-world").createDirectories()
        workDirectory.resolve("test-world_nether").createDirectories()
        workDirectory.resolve("test-world_the_end").createDirectories()
        val server = FakeManagedServer(directory.resolve("artifacts"), workDirectory = workDirectory)

        ResetActionExecutor.apply(listOf(ResetAction.DELETE_WORLD), server)

        assertFalse(workDirectory.resolve("test-world").exists())
        assertFalse(workDirectory.resolve("test-world_nether").exists())
        assertFalse(workDirectory.resolve("test-world_the_end").exists())
        assertTrue(directory.resolve("artifacts").resolve("reset-actions.txt").readLines().any {
            it.contains("DELETE_WORLD") && it.contains("test-world")
        })
    }

    @Test
    fun `delete player data keeps world but removes player files`() {
        val workDirectory = directory.resolve("server")
        val world = workDirectory.resolve("world")
        world.resolve("playerdata").createDirectories()
        world.resolve("advancements").createDirectories()
        world.resolve("stats").createDirectories()
        world.resolve("region").createDirectories()
        workDirectory.resolve("usercache.json").writeText("[]")
        val server = FakeManagedServer(directory.resolve("artifacts"), workDirectory = workDirectory)

        ResetActionExecutor.apply(listOf(ResetAction.DELETE_PLAYER_DATA), server)

        assertTrue(world.exists())
        assertTrue(world.resolve("region").exists())
        assertFalse(world.resolve("playerdata").exists())
        assertFalse(world.resolve("advancements").exists())
        assertFalse(world.resolve("stats").exists())
        assertFalse(workDirectory.resolve("usercache.json").exists())
    }

    @Test
    fun `reset actions skip external servers without work directories`() {
        val server = FakeManagedServer(directory.resolve("artifacts"))

        ResetActionExecutor.apply(listOf(ResetAction.DELETE_WORLD), server)

        assertTrue(
            directory.resolve("artifacts").resolve("reset-actions.txt")
                .readLines()
                .single()
                .contains("no-managed-work-directory"),
        )
    }
}
