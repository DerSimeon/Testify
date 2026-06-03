package lol.simeon.testify.suite.junit

import lol.simeon.testify.client.bot.MinecraftBot
import lol.simeon.testify.core.model.MinecraftVersion
import lol.simeon.testify.core.model.ServerAddress
import lol.simeon.testify.core.model.StatusResponse
import org.junit.jupiter.api.extension.AfterEachCallback
import org.junit.jupiter.api.extension.BeforeEachCallback
import org.junit.jupiter.api.extension.ExtensionContext
import org.junit.jupiter.api.extension.ParameterContext
import org.junit.jupiter.api.extension.ParameterResolver

public class TestifyExtension(
    private val configured: TestifyConfig? = null,
) : BeforeEachCallback, AfterEachCallback, ParameterResolver {
    private var activeContext: TestifyContext? = null

    public override fun beforeEach(context: ExtensionContext): Unit {
        activeContext = TestifyContext(configured ?: context.resolveConfig())
    }

    public override fun afterEach(context: ExtensionContext): Unit {
        activeContext?.close()
        activeContext = null
    }

    public override fun supportsParameter(
        parameterContext: ParameterContext,
        extensionContext: ExtensionContext,
    ): Boolean = parameterContext.parameter.type == TestifyContext::class.java

    public override fun resolveParameter(
        parameterContext: ParameterContext,
        extensionContext: ExtensionContext,
    ): Any = requireContext()

    public fun context(): TestifyContext = requireContext()

    public fun status(): StatusResponse = requireContext().status()

    public fun bot(name: String? = null): MinecraftBot =
        name?.let { requireContext().bot(it) } ?: requireContext().bot()

    public fun connectedBot(name: String? = null): MinecraftBot =
        name?.let { requireContext().connectedBot(it) } ?: requireContext().connectedBot()

    private fun requireContext(): TestifyContext =
        checkNotNull(activeContext) { "TestifyExtension is not active. Use it from inside a JUnit test method." }

    public companion object {
        public fun server(
            address: ServerAddress,
            version: MinecraftVersion,
            botNamePrefix: String = "Testify",
        ): TestifyExtension = TestifyExtension(TestifyConfig(address, version, botNamePrefix))
    }
}
