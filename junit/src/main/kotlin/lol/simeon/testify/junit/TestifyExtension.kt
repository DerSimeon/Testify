package lol.simeon.testify.junit

import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.name
import lol.simeon.testify.core.model.MinecraftVersion
import lol.simeon.testify.core.model.ServerAddress
import lol.simeon.testify.harness.ServerHarness
import lol.simeon.testify.harness.artifact.TestArtifacts
import lol.simeon.testify.harness.console.ServerConsole
import lol.simeon.testify.harness.lifecycle.ServerLifecycle
import lol.simeon.testify.harness.server.ManagedServer
import lol.simeon.testify.helper.session.HelperSession
import org.junit.jupiter.api.extension.AfterEachCallback
import org.junit.jupiter.api.extension.BeforeEachCallback
import org.junit.jupiter.api.extension.ExtensionContext
import org.junit.jupiter.api.extension.ParameterContext
import org.junit.jupiter.api.extension.ParameterResolver
import org.junit.jupiter.api.extension.TestExecutionExceptionHandler

/**
 * JUnit extension that starts a Testify server fixture and injects test parameters.
 */
public class TestifyExtension(
    private val configured: TestifyConfig? = null,
    private val harness: ServerHarness = ServerHarness(),
) : BeforeEachCallback, AfterEachCallback, ParameterResolver, TestExecutionExceptionHandler {
    private var activeContext: TestifyContext? = null
    private var testFailed: Boolean = false

    /** Starts the configured server before each test. */
    public override fun beforeEach(context: ExtensionContext): Unit {
        testFailed = false
        val config = configured ?: AnnotationConfigResolver.resolve(context)
        StaleArtifacts.clearOnce(config.server.artifactDirectory)
        val server = if (config.server.runOnce) {
            sharedServer(context, config).server
        } else {
            startServer(config)
        }
        activeContext = TestifyContext(config, server)
    }

    /** Stops the server after each test and cleans managed work directories on success. */
    public override fun afterEach(context: ExtensionContext): Unit {
        val current = activeContext
        val stopServer = current?.config?.server?.runOnce != true
        current?.closeTestResources(stopServer)
        if (current != null && stopServer) {
            runShutdownResetActions(current)
        }
        if (!testFailed && current != null && stopServer) {
            cleanSuccessfulWorkDirectory(current.server.workDirectory)
        }
        activeContext = null
    }

    /** Writes a failure artifact before rethrowing the test failure. */
    public override fun handleTestExecutionException(context: ExtensionContext, throwable: Throwable): Unit {
        testFailed = true
        activeContext?.artifacts?.append("failure.txt", throwable.stackTraceToString())
        throw throwable
    }

    /** Returns true for Testify-supported injectable parameter types. */
    public override fun supportsParameter(
        parameterContext: ParameterContext,
        extensionContext: ExtensionContext,
    ): Boolean {
        val type = parameterContext.parameter.type
        return type == TestifyContext::class.java ||
            type == ManagedServer::class.java ||
            type == ServerConsole::class.java ||
            type == TestArtifacts::class.java ||
            type == HelperSession::class.java
    }

    /** Resolves a supported Testify parameter from the active context. */
    public override fun resolveParameter(parameterContext: ParameterContext, extensionContext: ExtensionContext): Any {
        val context = requireContext()
        return when (parameterContext.parameter.type) {
            TestifyContext::class.java -> context
            ManagedServer::class.java -> context.server
            ServerConsole::class.java -> context.console
            TestArtifacts::class.java -> context.artifacts
            HelperSession::class.java -> context.helper
            else -> error("Unsupported Testify parameter: ${parameterContext.parameter.type.name}")
        }
    }

    /** Returns the active context for programmatic extension registration. */
    public fun context(): TestifyContext = requireContext()

    /** Creates a bot from the active context. */
    public fun bot(name: String? = null): Bot =
        name?.let { requireContext().bot(it) } ?: requireContext().bot()

    /** Creates and connects a bot from the active context. */
    public fun connectBot(name: String? = null): Bot =
        name?.let { requireContext().connectBot(it) } ?: requireContext().connectBot()

    private fun requireContext(): TestifyContext =
        checkNotNull(activeContext) { "TestifyExtension is not active. Use it from inside a JUnit test method." }

    private fun startServer(config: TestifyConfig): ManagedServer =
        when (config.server.lifecycle) {
            ServerLifecycle.MANAGED -> harness.startManaged(config.server.managed(config.helperPluginEnabled))
            ServerLifecycle.EXTERNAL -> harness.external(config.server.external(), config.server.artifactDirectory)
        }

    private fun sharedServer(context: ExtensionContext, config: TestifyConfig): SharedServerResource {
        val namespace = ExtensionContext.Namespace.create(TestifyExtension::class.java, context.requiredTestClass)
        val key = "server-${config.server.hashCode()}"
        val store = context.root.getStore(namespace)
        val existing = store.get(key, SharedServerResource::class.java)
        if (existing != null) {
            return existing
        }
        return SharedServerResource(config, startServer(config)).also { resource ->
            store.put(key, resource)
        }
    }

    private fun runShutdownResetActions(context: TestifyContext) {
        runCatching { ResetActionExecutor.apply(context.config.server.resetActions, context.server) }
            .onFailure { failure ->
                context.artifacts.append("reset-failure.txt", failure.stackTraceToString())
                if (!testFailed) {
                    throw IllegalStateException("Failed to reset Testify server files.", failure)
                }
            }
    }

    private fun cleanSuccessfulWorkDirectory(workDirectory: Path?) {
        val directory = workDirectory?.toAbsolutePath() ?: return
        val tempDirectory = Path.of(System.getProperty("java.io.tmpdir")).toAbsolutePath()
        val buildServerDirectory = Path.of("build", "testify-server").toAbsolutePath()
        val isTestifyTemp = directory.startsWith(tempDirectory) && directory.name.startsWith("testify-")
        val isTestifyBuildDirectory = directory.startsWith(buildServerDirectory)
        if (!isTestifyTemp && !isTestifyBuildDirectory) {
            return
        }
        Files.walk(directory).use { paths ->
            paths.sorted(Comparator.reverseOrder())
                .forEach { Files.deleteIfExists(it) }
        }
    }

    public companion object {
        /**
         * Creates an extension configured for an already-running external server.
         */
        public fun external(
            address: ServerAddress,
            version: MinecraftVersion,
            botNamePrefix: String = "Testify",
        ): TestifyExtension {
            val fixture = ServerFixtureConfig(
                lifecycle = ServerLifecycle.EXTERNAL,
                version = version,
                host = address.host,
                port = address.port,
            )
            return TestifyExtension(TestifyConfig(fixture, botNamePrefix))
        }
    }
}

private class SharedServerResource(
    val config: TestifyConfig,
    val server: ManagedServer,
) : AutoCloseable {
    override fun close() {
        server.close()
        ResetActionExecutor.apply(config.server.resetActions, server)
    }
}
