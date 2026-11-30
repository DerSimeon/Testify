package lol.simeon.testify.junit

import java.nio.file.Path
import java.time.Duration
import kotlin.io.path.exists
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.junit.jupiter.api.io.TempDir

class StaleArtifactsAndTimeoutTest {
    @TempDir
    lateinit var directory: Path

    @Test
    fun `artifacts of earlier runs are cleared once per jvm`() {
        val failure = directory.resolve("failure.txt").apply { writeText("old") }
        val unrelated = directory.resolve("notes.txt").apply { writeText("mine") }
        val oldRun = directory.resolve("server-latest-run2.log").apply { writeText("old") }

        StaleArtifacts.clearOnce(directory)

        assertFalse(failure.exists())
        assertFalse(oldRun.exists())
        assertTrue(unrelated.exists())

        failure.writeText("from this run")
        StaleArtifacts.clearOnce(directory)

        assertTrue(failure.exists())
    }

    @Test
    fun `startup timeout comes from the annotation and the system property wins`() {
        val annotation = TimeoutFixture::class.java.getAnnotation(TestifyServer::class.java)

        assertEquals(Duration.ofSeconds(90), startupTimeout(annotation))

        System.setProperty("testify.startupTimeout", "240")
        try {
            assertEquals(Duration.ofSeconds(240), startupTimeout(annotation))
        } finally {
            System.clearProperty("testify.startupTimeout")
        }
    }

    @Test
    fun `new annotation settings reach the managed server config`() {
        val annotation = TimeoutFixture::class.java.getAnnotation(TestifyServer::class.java)

        val managed = AnnotationConfigResolver.resolve(annotation).server.managed(helperPluginEnabled = false)

        assertEquals("/opt/jdk/bin/java", managed.launch.javaExecutable)
        assertTrue(managed.artifacts.cleanStart)
        assertEquals(listOf(Path.of("src/test/resources/server")), managed.artifacts.files)
    }

    private fun startupTimeout(annotation: TestifyServer): Duration =
        AnnotationConfigResolver.resolve(annotation).server.managed(helperPluginEnabled = false).launch.startupTimeout
}

@TestifyServer(
    startupTimeoutSeconds = 90,
    javaExecutable = "/opt/jdk/bin/java",
    cleanStart = true,
    files = ["src/test/resources/server"],
)
private class TimeoutFixture
