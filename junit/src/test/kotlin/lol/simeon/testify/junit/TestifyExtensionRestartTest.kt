package lol.simeon.testify.junit

import java.nio.file.Files
import java.nio.file.Path
import java.util.jar.Attributes
import java.util.jar.JarEntry
import java.util.jar.JarOutputStream
import java.util.jar.Manifest
import javax.tools.ToolProvider
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertSame
import lol.simeon.testify.harness.console.ServerConsole
import lol.simeon.testify.harness.server.ManagedServer
import org.junit.jupiter.api.extension.RegisterExtension

class TestifyExtensionRestartTest {
    @Test
    fun `injected console follows a managed server restart`(server: ManagedServer, console: ServerConsole) {
        server.stop()
        server.start()

        assertSame(console, server.console)
        console.send("say after restart")
        assertNotNull(console.awaitLineContaining("CMD:say after restart"))
    }

    companion object {
        @JvmField
        @RegisterExtension
        val extension: TestifyExtension = TestifyExtension(
            TestifyConfig(
                server = ServerFixtureConfig(
                    serverJar = fakeServerJar(Files.createTempDirectory("testify-restart-jar")),
                    downloadServer = false,
                    artifactDirectory = Path.of("build", "testify-artifacts", "restart"),
                    aikarFlags = false,
                    acceptEula = true,
                ),
                helperPluginEnabled = false,
            ),
        )

        private fun fakeServerJar(directory: Path): Path {
            val source = directory.resolve("FakeServer.java")
            Files.writeString(
                source,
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
                """.trimIndent(),
            )
            val compiler = checkNotNull(ToolProvider.getSystemJavaCompiler()) { "JDK compiler is required." }
            check(compiler.run(null, null, null, source.toString()) == 0) { "Fake server source did not compile." }
            val manifest = Manifest()
            manifest.mainAttributes[Attributes.Name.MANIFEST_VERSION] = "1.0"
            manifest.mainAttributes[Attributes.Name.MAIN_CLASS] = "FakeServer"
            val jar = directory.resolve("fake-server.jar")
            JarOutputStream(Files.newOutputStream(jar), manifest).use { output ->
                output.putNextEntry(JarEntry("FakeServer.class"))
                Files.copy(directory.resolve("FakeServer.class"), output)
                output.closeEntry()
            }
            return jar
        }
    }
}
