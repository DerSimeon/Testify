package lol.simeon.testify.harness.artifact

import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.readText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import lol.simeon.testify.core.model.MinecraftVersion
import lol.simeon.testify.harness.config.ManagedServerConfig
import lol.simeon.testify.harness.config.ServerArtifactsConfig
import lol.simeon.testify.harness.config.ServerDownloadConfig
import lol.simeon.testify.harness.platform.TestifyPlatform
import org.junit.jupiter.api.io.TempDir

class DefaultServerArtifactResolverTest {
    @TempDir
    lateinit var directory: Path

    @Test
    fun `uses configured local server jar`() {
        val jar = Files.writeString(directory.resolve("server.jar"), "not really a jar")
        val config = ManagedServerConfig(artifacts = ServerArtifactsConfig(serverJar = jar))

        val resolved = DefaultServerArtifactResolver().resolve(config)

        assertEquals(jar, resolved)
    }

    @Test
    fun `fails clearly when downloads are disabled and no artifact source is configured`() {
        val failure = assertFailsWith<IllegalStateException> {
            DefaultServerArtifactResolver().resolve(
                ManagedServerConfig(
                    artifacts = ServerArtifactsConfig(download = ServerDownloadConfig(enabled = false)),
                ),
            )
        }

        assertTrue(failure.message.orEmpty().contains("No server artifact source configured"))
    }

    @Test
    fun `paper latest stable build resolves server default download with user agent`() {
        FakeHttpServer().use { server ->
            server.respond(
                "/v3/projects/paper/versions/1.21.11/builds",
                """
                [
                  {"id":"10","channel":"BETA","downloads":{"server:default":{"url":"/download/beta.jar"}}},
                  {"id":"11","channel":"STABLE","downloads":{"server:default":{"url":"/download/stable.jar"}}}
                ]
                """.trimIndent(),
            )
            server.respond("/download/stable.jar", "stable paper")
            val config = managedConfig(
                platform = TestifyPlatform.PAPER,
                download = ServerDownloadConfig(paperBaseUrl = server.uri()),
            )

            val resolved = DefaultServerArtifactResolver().resolve(config)

            assertEquals("stable paper", resolved.readText())
            assertEquals("paper-1.21.11-11.jar", resolved.fileName.toString())
            assertEquals(ServerDownloadConfig.DEFAULT_USER_AGENT, server.lastHeader(BUILDS_PATH, "User-Agent"))
            assertEquals(1, server.requestCount("/download/stable.jar"))
        }
    }

    @Test
    fun `paper exact build can be selected`() {
        FakeHttpServer().use { server ->
            server.respond(
                BUILDS_PATH,
                """
                [
                  {"id":"10","channel":"STABLE","downloads":{"server:default":{"url":"/download/10.jar"}}},
                  {"id":"11","channel":"STABLE","downloads":{"server:default":{"url":"/download/11.jar"}}}
                ]
                """.trimIndent(),
            )
            server.respond("/download/10.jar", "build 10")
            val config = managedConfig(
                download = ServerDownloadConfig(build = "10", paperBaseUrl = server.uri()),
            )

            val resolved = DefaultServerArtifactResolver().resolve(config)

            assertEquals("build 10", resolved.readText())
            assertEquals("paper-1.21.11-10.jar", resolved.fileName.toString())
        }
    }

    @Test
    fun `paper missing exact build fails clearly`() {
        FakeHttpServer().use { server ->
            server.respond(
                BUILDS_PATH,
                """[{"id":"10","channel":"STABLE","downloads":{"server:default":{"url":"/download/10.jar"}}}]""",
            )
            val config = managedConfig(
                download = ServerDownloadConfig(build = "999", paperBaseUrl = server.uri()),
            )

            val failure = assertFailsWith<IllegalStateException> {
                DefaultServerArtifactResolver().resolve(config)
            }

            assertTrue(failure.message.orEmpty().contains("Build 999 does not exist"))
        }
    }

    @Test
    fun `paper build without id fails clearly`() {
        FakeHttpServer().use { server ->
            server.respond(
                BUILDS_PATH,
                """[{"channel":"STABLE","downloads":{"server:default":{"url":"/download/nameless.jar"}}}]""",
            )
            val config = managedConfig(download = ServerDownloadConfig(paperBaseUrl = server.uri()))

            val failure = assertFailsWith<IllegalStateException> {
                DefaultServerArtifactResolver().resolve(config)
            }

            assertTrue(failure.message.orEmpty().contains("missing an id"))
        }
    }

    @Test
    fun `paper missing stable build fails clearly`() {
        FakeHttpServer().use { server ->
            server.respond(BUILDS_PATH, """[{"id":"10","channel":"BETA","downloads":{}}]""")
            val config = managedConfig(download = ServerDownloadConfig(paperBaseUrl = server.uri()))

            val failure = assertFailsWith<IllegalStateException> {
                DefaultServerArtifactResolver().resolve(config)
            }

            assertTrue(failure.message.orEmpty().contains("No STABLE build exists"))
        }
    }

    @Test
    fun `paper api error response fails clearly`() {
        FakeHttpServer().use { server ->
            server.respond(BUILDS_PATH, """{"ok":false,"message":"unknown version"}""")
            val config = managedConfig(download = ServerDownloadConfig(paperBaseUrl = server.uri()))

            val failure = assertFailsWith<IllegalStateException> {
                DefaultServerArtifactResolver().resolve(config)
            }

            assertTrue(failure.message.orEmpty().contains("unknown version"))
        }
    }

    @Test
    fun `paper http error response fails clearly`() {
        FakeHttpServer().use { server ->
            server.respond(BUILDS_PATH, "unavailable", statusCode = 503)
            val config = managedConfig(download = ServerDownloadConfig(paperBaseUrl = server.uri()))

            val failure = assertFailsWith<IllegalStateException> {
                DefaultServerArtifactResolver().resolve(config)
            }

            assertTrue(failure.message.orEmpty().contains("HTTP 503"))
        }
    }

    @Test
    fun `paper malformed build response fails clearly`() {
        FakeHttpServer().use { server ->
            server.respond(BUILDS_PATH, """{"ok":true}""")
            val config = managedConfig(download = ServerDownloadConfig(paperBaseUrl = server.uri()))

            val failure = assertFailsWith<IllegalArgumentException> {
                DefaultServerArtifactResolver().resolve(config)
            }

            assertTrue(failure.message.orEmpty().contains("unexpected builds response"))
        }
    }

    @Test
    fun `paper stable build without server download fails clearly`() {
        FakeHttpServer().use { server ->
            server.respond(BUILDS_PATH, """[{"id":"11","channel":"STABLE","downloads":{}}]""")
            val config = managedConfig(download = ServerDownloadConfig(paperBaseUrl = server.uri()))

            val failure = assertFailsWith<IllegalStateException> {
                DefaultServerArtifactResolver().resolve(config)
            }

            assertTrue(failure.message.orEmpty().contains("no server:default download"))
        }
    }

    @Test
    fun `purpur latest download resolves and caches`() {
        FakeHttpServer().use { server ->
            server.respond("/v2/purpur/1.21.11/latest/download", "purpur latest")
            val config = managedConfig(
                platform = TestifyPlatform.PURPUR,
                download = ServerDownloadConfig(purpurBaseUrl = server.uri()),
            )

            val first = DefaultServerArtifactResolver().resolve(config)
            val second = DefaultServerArtifactResolver().resolve(config)

            assertEquals(first, second)
            assertEquals("purpur latest", first.readText())
            assertEquals("purpur-1.21.11-latest.jar", first.fileName.toString())
            assertEquals(1, server.requestCount("/v2/purpur/1.21.11/latest/download"))
        }
    }

    @Test
    fun `purpur exact build download resolves`() {
        FakeHttpServer().use { server ->
            server.respond("/v2/purpur/1.21.11/123/download", "purpur 123")
            val config = managedConfig(
                platform = TestifyPlatform.PURPUR,
                download = ServerDownloadConfig(build = "123", purpurBaseUrl = server.uri()),
            )

            val resolved = DefaultServerArtifactResolver().resolve(config)

            assertEquals("purpur 123", resolved.readText())
            assertEquals("purpur-1.21.11-123.jar", resolved.fileName.toString())
        }
    }

    @Test
    fun `failed download response fails clearly`() {
        FakeHttpServer().use { server ->
            server.respond(
                BUILDS_PATH,
                """[{"id":"11","channel":"STABLE","downloads":{"server:default":{"url":"/download/fail.jar"}}}]""",
            )
            server.respond("/download/fail.jar", "nope", statusCode = 500)
            val config = managedConfig(download = ServerDownloadConfig(paperBaseUrl = server.uri()))

            val failure = assertFailsWith<IllegalStateException> {
                DefaultServerArtifactResolver().resolve(config)
            }

            assertTrue(failure.message.orEmpty().contains("HTTP 500"))
        }
    }

    @Test
    fun `spigot automatic download is rejected`() {
        val config = managedConfig(platform = TestifyPlatform.SPIGOT)

        val failure = assertFailsWith<IllegalStateException> {
            DefaultServerArtifactResolver().resolve(config)
        }

        assertTrue(failure.message.orEmpty().contains("Automatic Spigot downloads are unsupported"))
    }

    @Test
    fun `paper fill project names cover paper folia and velocity`() {
        assertEquals("paper", TestifyPlatform.PAPER.paperFillProject())
        assertEquals("folia", TestifyPlatform.FOLIA.paperFillProject())
        assertEquals("velocity", TestifyPlatform.VELOCITY.paperFillProject())
        assertFailsWith<IllegalStateException> {
            TestifyPlatform.PURPUR.paperFillProject()
        }
    }

    private fun managedConfig(
        platform: TestifyPlatform = TestifyPlatform.PAPER,
        download: ServerDownloadConfig = ServerDownloadConfig(),
    ): ManagedServerConfig =
        ManagedServerConfig(
            platform = platform,
            version = MinecraftVersion.V1_21_11,
            artifacts = ServerArtifactsConfig(
                download = download,
                cacheDirectory = directory.resolve("cache"),
            ),
        )

    private companion object {
        private const val BUILDS_PATH = "/v3/projects/paper/versions/1.21.11/builds"
    }
}
