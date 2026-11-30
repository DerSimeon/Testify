package lol.simeon.testify.junit

import lol.simeon.testify.harness.lifecycle.ServerLifecycle
import lol.simeon.testify.harness.platform.TestifyPlatform
import org.junit.jupiter.api.extension.ExtendWith

/**
 * Registers the Testify JUnit extension and describes the server fixture for a test class or method.
 *
 * Managed Paper is the default. Use [lifecycle] `EXTERNAL` when pointing tests at an already-running
 * offline-mode server.
 */
@Target(AnnotationTarget.CLASS, AnnotationTarget.FUNCTION)
@Retention(AnnotationRetention.RUNTIME)
@ExtendWith(TestifyExtension::class)
@Suppress("LongParameterList")
public annotation class TestifyServer(
    public val lifecycle: ServerLifecycle = ServerLifecycle.MANAGED,
    public val platform: TestifyPlatform = TestifyPlatform.PAPER,
    public val host: String = "127.0.0.1",
    public val port: Int = 0,
    /** Minecraft version; the JVM system property `testify.version`, when set and non-blank, overrides it. */
    public val version: String = "26.3",
    public val plugins: Array<String> = [],
    public val serverJar: String = "",
    public val downloadServer: Boolean = true,
    public val serverBuild: String = "latest",
    public val userAgent: String = "Testify/1.0.0",
    public val helperPlugin: Boolean = true,
    public val runOnce: Boolean = false,
    public val workDir: String = "",
    /** Deletes plugin data folders on every start instead of only replacing the plugin jars. */
    public val wipePluginData: Boolean = false,
    public val minRam: String = "512M",
    public val maxRam: String = "1G",
    public val aikarFlags: Boolean = true,
    public val javaArgs: Array<String> = [],
    public val resetActions: Array<ResetAction> = [],
    /**
     * Extra `server.properties` entries as `key=value`, such as `level-type=minecraft:flat`.
     * They override Testify's defaults.
     */
    public val serverProperties: Array<String> = [],
    public val botNamePrefix: String = "Testify",
    public val reportDir: String = "build/testify-artifacts",
    /** Set to `true` only if you accept https://aka.ms/MinecraftEULA. Managed servers do not start without it. */
    public val acceptEula: Boolean = false,
    /** Seconds to wait for server readiness; the system property `testify.startupTimeout` overrides it. */
    public val startupTimeoutSeconds: Long = 60,
    /** `java` binary for the server; blank uses the JVM running the tests. */
    public val javaExecutable: String = "",
    /** Deletes world, player and plugin data before the server starts. */
    public val cleanStart: Boolean = false,
    /** Directories whose contents are copied into the server directory before it starts. */
    public val files: Array<String> = [],
)
