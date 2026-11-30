package lol.simeon.testify.harness.config

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ServerLaunchConfigTest {
    @Test
    fun `default java arguments include heap and aikar flags`() {
        val arguments = ServerLaunchConfig.defaultJavaArguments(minimumHeap = "256M", maximumHeap = "768M")

        assertEquals("-Xms256M", arguments.first())
        assertEquals("-Xmx768M", arguments[1])
        assertTrue("-XX:+UseG1GC" in arguments)
        assertTrue("-Daikars.new.flags=true" in arguments)
    }

    @Test
    fun `default java executable is the one running the tests`() {
        val executable = java.nio.file.Path.of(ServerLaunchConfig().javaExecutable)

        assertEquals(java.nio.file.Path.of(System.getProperty("java.home"), "bin", "java"), executable)
    }

    @Test
    fun `default java arguments can disable aikar flags`() {
        val arguments = ServerLaunchConfig.defaultJavaArguments(
            minimumHeap = "256M",
            maximumHeap = "768M",
            aikarFlags = false,
        )

        assertEquals(listOf("-Xms256M", "-Xmx768M"), arguments)
    }
}
