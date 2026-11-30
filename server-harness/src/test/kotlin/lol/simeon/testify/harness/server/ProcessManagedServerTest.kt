package lol.simeon.testify.harness.server

import java.nio.file.Files
import java.nio.file.Path
import java.util.jar.Attributes
import java.util.jar.JarEntry
import java.util.jar.JarOutputStream
import java.util.jar.Manifest
import javax.tools.ToolProvider
import kotlin.io.path.readText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import lol.simeon.testify.harness.artifact.FakeHttpServer
import lol.simeon.testify.harness.ServerHarness
import lol.simeon.testify.harness.config.ManagedServerConfig
import lol.simeon.testify.harness.config.ServerArtifactsConfig
import lol.simeon.testify.harness.config.ServerLaunchConfig
import lol.simeon.testify.harness.config.ServerPropertiesConfig
import org.junit.jupiter.api.io.TempDir

class ProcessManagedServerTest {
    @TempDir
    lateinit var directory: Path

    @Test
    fun `starts fake server captures console output and writes artifacts`() {
        val jar = fakeServerJar(directory)
        val config = ManagedServerConfig(
            properties = ServerPropertiesConfig(eulaAccepted = true),
            artifacts = ServerArtifactsConfig(
                serverJar = jar,
                artifactDirectory = directory.resolve("artifacts"),
                workDirectory = directory.resolve("work"),
            ),
            launch = ServerLaunchConfig(
                javaArguments = emptyList(),
                startupTimeout = java.time.Duration.ofSeconds(5),
                shutdownTimeout = java.time.Duration.ofSeconds(5),
            ),
        )

        ServerHarness().startManaged(config).use { server ->
            server.console.send("say hello")
            val line = server.console.awaitLineContaining("CMD:say hello")
            assertNotNull(line)
            assertTrue(Files.isRegularFile(server.workDirectory?.resolve("server.properties")))
        }

        val log = directory.resolve("artifacts").resolve("server.log").readText()
        assertTrue(log.contains("Done (0.1s)! For help, type"))
        assertTrue(log.contains("CMD:stop"))
    }

    @Test
    fun `starts downloaded fake server and copies plugin jars`() {
        val jar = fakeServerJar(directory)
        val plugin = Files.writeString(directory.resolve("example-plugin.jar"), "plugin")
        FakeHttpServer().use { http ->
            http.respondBytes("/fake-server.jar", Files.readAllBytes(jar))
            val config = ManagedServerConfig(
                properties = ServerPropertiesConfig(eulaAccepted = true),
                artifacts = ServerArtifactsConfig(
                    downloadUrl = http.uri("/fake-server.jar"),
                    cacheDirectory = directory.resolve("cache"),
                    artifactDirectory = directory.resolve("downloaded-artifacts"),
                    workDirectory = directory.resolve("downloaded-work"),
                ),
                plugins = listOf(plugin),
                launch = ServerLaunchConfig(
                    javaArguments = emptyList(),
                    startupTimeout = java.time.Duration.ofSeconds(5),
                    shutdownTimeout = java.time.Duration.ofSeconds(5),
                ),
            )

            ServerHarness().startManaged(config).use { server ->
                assertTrue(Files.isRegularFile(server.workDirectory?.resolve("plugins")?.resolve(plugin.fileName)))
            }

            assertTrue(Files.isRegularFile(directory.resolve("cache").resolve("paper-26.3.jar")))
            assertEquals(1, http.requestCount("/fake-server.jar"))
        }
    }

    @Test
    fun `readiness timeout writes startup diagnostics and server logs`() {
        val jar = fakeServerJar(directory.resolve("timeout"), timeoutServerSource())
        val config = ManagedServerConfig(
            properties = ServerPropertiesConfig(eulaAccepted = true),
            artifacts = ServerArtifactsConfig(
                serverJar = jar,
                artifactDirectory = directory.resolve("timeout-artifacts"),
                workDirectory = directory.resolve("timeout-work"),
            ),
            launch = ServerLaunchConfig(
                javaArguments = emptyList(),
                startupTimeout = java.time.Duration.ofMillis(200),
                shutdownTimeout = java.time.Duration.ofSeconds(2),
            ),
        )

        val failure = assertFailsWith<IllegalStateException> {
            ServerHarness().startManaged(config)
        }

        assertTrue(failure.message.orEmpty().contains("Recent server output"))
        assertTrue(
            directory.resolve("timeout-artifacts").resolve("server.log").readText().contains("Boot failed"),
        )
        assertTrue(
            directory.resolve("timeout-artifacts").resolve("startup-failure.txt").readText().contains("Boot failed"),
        )
        assertTrue(Files.isRegularFile(directory.resolve("timeout-artifacts").resolve("server-workdir.txt")))
    }

    @Test
    fun `startup fails immediately when server process exits before readiness`() {
        val jar = fakeServerJar(directory.resolve("exit"), exitingServerSource())
        val config = ManagedServerConfig(
            properties = ServerPropertiesConfig(eulaAccepted = true),
            artifacts = ServerArtifactsConfig(
                serverJar = jar,
                artifactDirectory = directory.resolve("exit-artifacts"),
                workDirectory = directory.resolve("exit-work"),
            ),
            launch = ServerLaunchConfig(
                javaArguments = emptyList(),
                startupTimeout = java.time.Duration.ofSeconds(5),
                shutdownTimeout = java.time.Duration.ofSeconds(2),
            ),
        )

        val failure = assertFailsWith<IllegalStateException> {
            ServerHarness().startManaged(config)
        }

        assertTrue(failure.message.orEmpty().contains("exited with code 13"))
        assertTrue(failure.message.orEmpty().contains("Boot failed fast"))
        assertTrue(
            directory.resolve("exit-artifacts").resolve("startup-failure.txt").readText().contains("Boot failed fast"),
        )
    }

    @Test
    fun `restart waits for readiness and keeps the original console working`() {
        val config = restartConfig("restart")

        ServerHarness().startManaged(config).use { server ->
            val console = server.console
            console.send("say first")
            assertNotNull(console.awaitLineContaining("CMD:say first"))
            server.stop()

            val stopped = assertFailsWith<IllegalStateException> { console.send("say stopped") }
            assertTrue(stopped.message.orEmpty().contains("not running"))

            server.start()
            assertSame(console, server.console)
            assertNotNull(console.awaitLineContaining("Done (", java.time.Duration.ZERO))
            assertNull(console.awaitLineContaining("CMD:say first", java.time.Duration.ofMillis(100)))
            console.send("say second")
            assertNotNull(console.awaitLineContaining("CMD:say second"))
            assertTrue(console.lines().contains("CMD:say first"))
        }
    }

    @Test
    fun `restart appends each run to server log and keeps every latest log`() {
        val config = restartConfig("runs")

        ServerHarness().startManaged(config).use { server ->
            server.console.send("say first")
            assertNotNull(server.console.awaitLineContaining("CMD:say first"))
            server.stop()
            server.start()
            server.console.send("say second")
            assertNotNull(server.console.awaitLineContaining("CMD:say second"))
        }

        val artifacts = directory.resolve("runs-artifacts")
        val log = artifacts.resolve("server.log").readText()
        val firstRun = log.indexOf("--- run 1 started ")
        val secondRun = log.indexOf("--- run 2 started ")
        assertTrue(firstRun in 0 until secondRun, log)
        assertEquals(1, Regex("CMD:say first").findAll(log).count(), log)
        assertTrue(log.indexOf("CMD:say first") in firstRun until secondRun, log)
        assertTrue(log.indexOf("CMD:say second") > secondRun, log)
        assertEquals(2, Regex.fromLiteral("Done (").findAll(log).count(), log)
        val latest = artifacts.resolve("server-latest.log").readText()
        val previous = artifacts.resolve("server-latest-run1.log").readText()
        assertTrue(latest.startsWith("latest "))
        assertTrue(previous.startsWith("latest "))
        assertNotEquals(previous, latest)
    }

    @Test
    fun `failed second start writes startup diagnostics for that run`() {
        val config = restartConfig("refail")
        val server = ServerHarness().startManaged(config)
        server.stop()
        Files.writeString(directory.resolve("refail-work").resolve("fail"), "")

        val failure = assertFailsWith<IllegalStateException> { server.start() }

        assertTrue(failure.message.orEmpty().contains("exited with code 7"))
        val diagnostics = directory.resolve("refail-artifacts").resolve("startup-failure.txt").readText()
        assertTrue(diagnostics.contains("Boot failed on restart"))
        assertFalse(diagnostics.contains("Booting"))
        val serverLog = directory.resolve("refail-artifacts").resolve("server.log").readText()
        assertTrue(serverLog.contains("--- run 2 started "))
    }

    @Test
    fun `starts craftbukkit main jar with run task library layout`() {
        val runDirectory = directory.resolve("run-task")
        val dependencyJar = joptSimpleJar(runDirectory.resolve("libraries"))
        val serverJar = craftBukkitMainJar(
            outputDirectory = runDirectory.resolve("versions").resolve("1.21.11"),
            dependencyJar = dependencyJar,
        )
        val config = ManagedServerConfig(
            properties = ServerPropertiesConfig(eulaAccepted = true),
            artifacts = ServerArtifactsConfig(
                serverJar = serverJar,
                artifactDirectory = directory.resolve("run-task-artifacts"),
                workDirectory = directory.resolve("run-task-work"),
            ),
            launch = ServerLaunchConfig(
                javaArguments = emptyList(),
                startupTimeout = java.time.Duration.ofSeconds(5),
                shutdownTimeout = java.time.Duration.ofSeconds(5),
            ),
        )

        ServerHarness().startManaged(config).use { server ->
            val line = server.console.awaitLineContaining("Done (0.1s)! For help, type")
            assertNotNull(line)
        }

        val argFile = directory.resolve("run-task-work").resolve("testify-server-classpath.args")
        assertTrue(argFile.readText().contains("jopt-simple.jar"))
    }

    private fun restartConfig(name: String): ManagedServerConfig =
        ManagedServerConfig(
            properties = ServerPropertiesConfig(eulaAccepted = true),
            artifacts = ServerArtifactsConfig(
                serverJar = fakeServerJar(directory.resolve(name), restartingServerSource()),
                artifactDirectory = directory.resolve("$name-artifacts"),
                workDirectory = directory.resolve("$name-work"),
            ),
            launch = ServerLaunchConfig(
                javaArguments = emptyList(),
                startupTimeout = java.time.Duration.ofSeconds(5),
                shutdownTimeout = java.time.Duration.ofSeconds(5),
            ),
        )

    private fun fakeServerJar(outputDirectory: Path, sourceText: String = fakeServerSource()): Path {
        Files.createDirectories(outputDirectory)
        val source = outputDirectory.resolve("FakeServer.java")
        Files.writeString(source, sourceText)
        val compiler = ToolProvider.getSystemJavaCompiler()
        checkNotNull(compiler) { "JDK compiler is required for the fake server test." }
        check(compiler.run(null, null, null, source.toString()) == 0) {
            "Fake server source did not compile."
        }
        val manifest = Manifest()
        manifest.mainAttributes[Attributes.Name.MANIFEST_VERSION] = "1.0"
        manifest.mainAttributes[Attributes.Name.MAIN_CLASS] = "FakeServer"
        val jar = outputDirectory.resolve("fake-server.jar")
        JarOutputStream(Files.newOutputStream(jar), manifest).use { output ->
            output.putNextEntry(JarEntry("FakeServer.class"))
            Files.copy(outputDirectory.resolve("FakeServer.class"), output)
            output.closeEntry()
        }
        return jar
    }

    private fun joptSimpleJar(outputDirectory: Path): Path {
        val sourceDirectory = outputDirectory.resolve("source")
        val classesDirectory = outputDirectory.resolve("classes")
        val source = sourceDirectory.resolve("joptsimple").resolve("OptionException.java")
        Files.createDirectories(source.parent)
        Files.writeString(
            source,
            """
            package joptsimple;

            public class OptionException extends RuntimeException {
                public OptionException(String message) {
                    super(message);
                }
            }
            """.trimIndent(),
        )
        compileJava(source, classesDirectory)
        val jar = outputDirectory.resolve("jopt-simple.jar")
        jarClasses(classesDirectory, jar, Manifest())
        return jar
    }

    private fun craftBukkitMainJar(outputDirectory: Path, dependencyJar: Path): Path {
        val sourceDirectory = outputDirectory.resolve("source")
        val classesDirectory = outputDirectory.resolve("classes")
        val source = sourceDirectory.resolve("org").resolve("bukkit").resolve("craftbukkit").resolve("Main.java")
        Files.createDirectories(source.parent)
        Files.writeString(source, craftBukkitMainSource())
        compileJava(source, classesDirectory, dependencyJar)
        val manifest = Manifest()
        manifest.mainAttributes[Attributes.Name.MANIFEST_VERSION] = "1.0"
        manifest.mainAttributes[Attributes.Name.MAIN_CLASS] = "org.bukkit.craftbukkit.Main"
        val jar = outputDirectory.resolve("paper-26.3.jar")
        jarClasses(classesDirectory, jar, manifest)
        return jar
    }

    private fun compileJava(source: Path, outputDirectory: Path, classpath: Path? = null) {
        Files.createDirectories(outputDirectory)
        val compiler = ToolProvider.getSystemJavaCompiler()
        checkNotNull(compiler) { "JDK compiler is required for the fake server test." }
        val arguments = buildList {
            classpath?.let { path ->
                add("-classpath")
                add(path.toString())
            }
            add("-d")
            add(outputDirectory.toString())
            add(source.toString())
        }
        check(compiler.run(null, null, null, *arguments.toTypedArray()) == 0) {
            "Fake server source did not compile."
        }
    }

    private fun jarClasses(classesDirectory: Path, jar: Path, manifest: Manifest) {
        Files.createDirectories(jar.parent)
        JarOutputStream(Files.newOutputStream(jar), manifest).use { output ->
            Files.walk(classesDirectory).use { paths ->
                paths.filter { path -> Files.isRegularFile(path) }.forEach { classFile ->
                    val entryName = classesDirectory.relativize(classFile).toString().replace('\\', '/')
                    output.putNextEntry(JarEntry(entryName))
                    Files.copy(classFile, output)
                    output.closeEntry()
                }
            }
        }
    }

    private fun fakeServerSource(): String =
        """
        import java.io.BufferedReader;
        import java.io.InputStreamReader;

        public class FakeServer {
            public static void main(String[] args) throws Exception {
                System.out.println("Done (0.1s)! For help, type \"help\"");
                BufferedReader reader = new BufferedReader(new InputStreamReader(System.in));
                String line;
                while ((line = reader.readLine()) != null) {
                    System.out.println("CMD:" + line);
                    if ("stop".equals(line)) {
                        return;
                    }
                }
            }
        }
        """.trimIndent()

    private fun craftBukkitMainSource(): String =
        """
        package org.bukkit.craftbukkit;

        import java.io.BufferedReader;
        import java.io.InputStreamReader;
        import joptsimple.OptionException;

        public class Main {
            private static final Class<?> REQUIRED = OptionException.class;

            public static void main(String[] args) throws Exception {
                System.out.println("Loaded " + REQUIRED.getName());
                System.out.println("Done (0.1s)! For help, type \"help\"");
                BufferedReader reader = new BufferedReader(new InputStreamReader(System.in));
                String line;
                while ((line = reader.readLine()) != null) {
                    System.out.println("CMD:" + line);
                    if ("stop".equals(line)) {
                        return;
                    }
                }
            }
        }
        """.trimIndent()

    private fun restartingServerSource(): String =
        """
        import java.io.BufferedReader;
        import java.io.InputStreamReader;
        import java.nio.file.Files;
        import java.nio.file.Paths;

        public class FakeServer {
            public static void main(String[] args) throws Exception {
                if (Files.exists(Paths.get("fail"))) {
                    System.out.println("Boot failed on restart");
                    System.exit(7);
                }
                Files.createDirectories(Paths.get("logs"));
                Files.writeString(Paths.get("logs", "latest.log"), "latest " + System.nanoTime());
                System.out.println("Booting");
                Thread.sleep(300);
                System.out.println("Done (0.1s)! For help, type \"help\"");
                BufferedReader reader = new BufferedReader(new InputStreamReader(System.in));
                String line;
                while ((line = reader.readLine()) != null) {
                    System.out.println("CMD:" + line);
                    if ("stop".equals(line)) {
                        return;
                    }
                }
            }
        }
        """.trimIndent()

    private fun timeoutServerSource(): String =
        """
        public class FakeServer {
            public static void main(String[] args) throws Exception {
                System.out.println("Boot failed before readiness");
                Thread.sleep(10000);
            }
        }
        """.trimIndent()

    private fun exitingServerSource(): String =
        """
        public class FakeServer {
            public static void main(String[] args) {
                System.out.println("Boot failed fast");
                System.exit(13);
            }
        }
        """.trimIndent()
}
