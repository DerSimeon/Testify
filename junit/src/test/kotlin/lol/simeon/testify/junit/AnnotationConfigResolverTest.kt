package lol.simeon.testify.junit

import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import lol.simeon.testify.core.model.MinecraftVersion
import lol.simeon.testify.harness.lifecycle.ServerLifecycle
import lol.simeon.testify.harness.platform.TestifyPlatform
import org.junit.jupiter.api.extension.ExtensionContext

class AnnotationConfigResolverTest {
    @Test
    fun `maps managed download annotation values into config`() {
        val annotation = AnnotatedManagedTest::class.java.getAnnotation(TestifyServer::class.java)

        val config = AnnotationConfigResolver.resolve(annotation)

        assertEquals(ServerLifecycle.MANAGED, config.server.lifecycle)
        assertEquals(TestifyPlatform.PURPUR, config.server.platform)
        assertEquals(MinecraftVersion.V26_1_2, config.server.version)
        assertEquals("42", config.server.serverBuild)
        assertEquals("TestifyTests/1.0", config.server.userAgent)
        assertFalse(config.server.downloadServer)
        assertEquals("Plugin.jar", config.server.plugins.single().fileName.toString())
        assertTrue(config.server.runOnce)
        assertEquals(Path.of("build", "testify-server", "shared-fixture"), config.server.workDirectory)
        assertEquals("256M", config.server.minimumHeap)
        assertEquals("768M", config.server.maximumHeap)
        assertFalse(config.server.aikarFlags)
        assertEquals(listOf("-Dtestify.test=true"), config.server.javaArguments)
        assertEquals(listOf(ResetAction.DELETE_WORLD, ResetAction.DELETE_PLAYER_DATA), config.server.resetActions)
        assertEquals(
            mapOf("level-type" to "minecraft:flat", "motd" to "a=b"),
            config.server.managed(helperPluginEnabled = false).properties.extraProperties,
        )
    }

    @Test
    fun `eula is only accepted when the annotation says so`() {
        fun eulaAccepted(type: Class<*>): Boolean =
            AnnotationConfigResolver.resolve(type.getAnnotation(TestifyServer::class.java))
                .server.managed(helperPluginEnabled = false).properties.eulaAccepted

        assertFalse(eulaAccepted(AnnotatedVersionTest::class.java))
        assertTrue(eulaAccepted(AnnotatedEulaTest::class.java))
    }

    @Test
    fun `testify version system property overrides annotation version`() {
        val annotation = AnnotatedVersionTest::class.java.getAnnotation(TestifyServer::class.java)
        System.setProperty("testify.version", "1.21.11")
        try {
            val config = AnnotationConfigResolver.resolve(annotation)

            assertEquals(MinecraftVersion.V1_21_11, config.server.version)
        } finally {
            System.clearProperty("testify.version")
        }
    }

    @Test
    fun `default managed work directory is separated by resolved version`() {
        val context = java.lang.reflect.Proxy.newProxyInstance(
            ExtensionContext::class.java.classLoader,
            arrayOf(ExtensionContext::class.java),
        ) { _, method, _ ->
            when (method.name) {
                "getRequiredTestClass" -> AnnotatedVersionTest::class.java
                "getRequiredTestMethod" -> Any::class.java.getMethod("toString")
                "getUniqueId" -> "[engine:junit-jupiter]"
                else -> error("Unexpected ExtensionContext call: ${method.name}")
            }
        } as ExtensionContext
        System.setProperty("testify.version", "1.21.11")
        try {
            val workDirectory = checkNotNull(AnnotationConfigResolver.resolve(context).server.workDirectory)

            assertEquals(Path.of("build", "testify-server", "1.21.11"), workDirectory.parent)
        } finally {
            System.clearProperty("testify.version")
        }
    }

    @Test
    fun `external server config ignores managed download settings`() {
        val fixture = ServerFixtureConfig(
            lifecycle = ServerLifecycle.EXTERNAL,
            version = MinecraftVersion.V1_21_11,
            host = "localhost",
            port = 25565,
            downloadServer = true,
            serverBuild = "999",
        )

        val external = fixture.external()

        assertEquals("localhost", external.address.host)
        assertEquals(25565, external.address.port)
        assertEquals(MinecraftVersion.V1_21_11, external.version)
        assertEquals(TestifyPlatform.EXTERNAL, external.platform)
        assertNull(fixture.serverJar)
        assertTrue(fixture.downloadServer)
    }

    @Test
    fun `managed fixture config maps artifacts plugins and helper flag`() {
        val fixture = ServerFixtureConfig(
            platform = TestifyPlatform.PAPER,
            version = MinecraftVersion.V1_21_11,
            host = "127.0.0.1",
            port = 25570,
            plugins = listOf(Path.of("build", "libs", "plugin.jar")),
            serverJar = Path.of("servers", "paper.jar"),
            downloadServer = false,
            artifactDirectory = Path.of("build", "custom-artifacts"),
            workDirectory = Path.of("build", "custom-server"),
            minimumHeap = "384M",
            maximumHeap = "896M",
            aikarFlags = false,
            javaArguments = listOf("-Dcustom=true"),
            resetActions = listOf(ResetAction.DELETE_WORLD),
        )

        val managed = fixture.managed(helperPluginEnabled = false)

        assertEquals(TestifyPlatform.PAPER, managed.platform)
        assertEquals(MinecraftVersion.V1_21_11, managed.version)
        assertEquals("127.0.0.1", managed.network.host)
        assertEquals(25570, managed.network.port)
        assertEquals(Path.of("servers", "paper.jar"), managed.artifacts.serverJar)
        assertEquals(false, managed.artifacts.download.enabled)
        assertEquals(Path.of("build", "custom-artifacts"), managed.artifacts.artifactDirectory)
        assertEquals(Path.of("build", "custom-server"), managed.artifacts.workDirectory)
        assertEquals(Path.of("build", "libs", "plugin.jar"), managed.plugins.single())
        assertEquals(listOf("-Xms384M", "-Xmx896M", "-Dcustom=true"), managed.launch.javaArguments)
        assertEquals(listOf(ResetAction.DELETE_WORLD), fixture.resetActions)
        assertFalse(managed.helperPluginEnabled)
    }
}

@TestifyServer(version = "26.3")
private class AnnotatedVersionTest

@TestifyServer(acceptEula = true)
private class AnnotatedEulaTest
