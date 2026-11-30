package lol.simeon.testify.junit

import java.nio.file.Path
import java.time.Duration
import lol.simeon.testify.core.model.MinecraftVersion
import lol.simeon.testify.harness.config.ServerLaunchConfig
import lol.simeon.testify.harness.lifecycle.ServerLifecycle
import org.junit.jupiter.api.extension.ExtensionContext

internal object AnnotationConfigResolver {
    fun resolve(context: ExtensionContext): TestifyConfig {
        val annotation = context.requiredTestMethod.getAnnotation(TestifyServer::class.java)
            ?: context.requiredTestClass.getAnnotation(TestifyServer::class.java)
            ?: return TestifyConfig()
        return resolve(annotation, context)
    }

    fun resolve(annotation: TestifyServer): TestifyConfig {
        return resolve(annotation, null)
    }

    private fun resolve(annotation: TestifyServer, context: ExtensionContext?): TestifyConfig {
        val version = resolveVersion(annotation)
        val defaultWorkDirectory = context?.let { defaultWorkDirectory(it, annotation, version) }
        val startupSeconds = System.getProperty("testify.startupTimeout")?.takeIf { it.isNotBlank() }?.let {
            requireNotNull(it.toLongOrNull()) { "testify.startupTimeout must be whole seconds, but was '$it'." }
        } ?: annotation.startupTimeoutSeconds
        val fixture = ServerFixtureConfig(
            startupTimeout = Duration.ofSeconds(startupSeconds),
            javaExecutable = annotation.javaExecutable.ifBlank { ServerLaunchConfig.currentJavaExecutable() },
            cleanStart = annotation.cleanStart,
            files = annotation.files.map(Path::of),
            lifecycle = annotation.lifecycle,
            platform = annotation.platform,
            version = version,
            host = annotation.host,
            port = annotation.port,
            plugins = annotation.plugins.map(Path::of),
            serverJar = annotation.serverJar.takeIf { it.isNotBlank() }?.let(Path::of),
            downloadServer = annotation.downloadServer,
            serverBuild = annotation.serverBuild,
            userAgent = annotation.userAgent,
            artifactDirectory = Path.of(annotation.reportDir),
            workDirectory = annotation.workDir.takeIf { it.isNotBlank() }?.let(Path::of) ?: defaultWorkDirectory,
            wipePluginData = annotation.wipePluginData,
            runOnce = annotation.runOnce,
            acceptEula = annotation.acceptEula,
            minimumHeap = annotation.minRam,
            maximumHeap = annotation.maxRam,
            aikarFlags = annotation.aikarFlags,
            javaArguments = annotation.javaArgs.toList(),
            resetActions = annotation.resetActions.toList(),
            serverProperties = annotation.serverProperties.associate { entry ->
                val key = entry.substringBefore('=', missingDelimiterValue = "")
                require(key.isNotBlank()) { "Server property '$entry' must be written as key=value." }
                key to entry.substringAfter('=')
            },
        )
        return TestifyConfig(
            server = fixture,
            botNamePrefix = annotation.botNamePrefix,
            helperPluginEnabled = annotation.helperPlugin,
        )
    }

    private fun defaultWorkDirectory(
        context: ExtensionContext,
        annotation: TestifyServer,
        version: MinecraftVersion,
    ): Path? {
        if (annotation.lifecycle != ServerLifecycle.MANAGED) {
            return null
        }
        val className = context.requiredTestClass.simpleName
        val methodName = if (annotation.runOnce) {
            "shared"
        } else {
            context.requiredTestMethod.name + "-" + Integer.toHexString(context.uniqueId.hashCode())
        }
        // Per-version directories: a failed run keeps its world, and older servers cannot load newer worlds.
        return Path.of("build", "testify-server", version.id, sanitize("$className-$methodName"))
    }

    private fun resolveVersion(annotation: TestifyServer): MinecraftVersion =
        MinecraftVersion.parse(System.getProperty("testify.version")?.takeIf { it.isNotBlank() } ?: annotation.version)

    private fun sanitize(value: String): String =
        value.replace(UNSAFE_PATH_CHARS, "-").trim('-').ifBlank { "test" }

    private val UNSAFE_PATH_CHARS = Regex("[^A-Za-z0-9._-]+")
}
