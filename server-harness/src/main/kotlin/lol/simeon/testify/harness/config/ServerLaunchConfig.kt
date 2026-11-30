package lol.simeon.testify.harness.config

import java.nio.file.Path
import java.time.Duration

/**
 * Java process settings for a managed Minecraft server.
 */
public data class ServerLaunchConfig(
    public val javaExecutable: String = currentJavaExecutable(),
    public val javaArguments: List<String> = defaultJavaArguments(),
    public val serverArguments: List<String> = listOf("nogui"),
    public val startupTimeout: Duration = Duration.ofSeconds(60),
    public val shutdownTimeout: Duration = Duration.ofSeconds(15),
    public val readinessPattern: Regex = Regex("Done \\([^)]+\\)! For help, type"),
) {
    init {
        require(javaExecutable.isNotBlank()) { "Java executable cannot be blank." }
        require(!startupTimeout.isNegative && !startupTimeout.isZero) { "Startup timeout must be positive." }
        require(!shutdownTimeout.isNegative && !shutdownTimeout.isZero) { "Shutdown timeout must be positive." }
    }

    public companion object {
        /** The `java` binary of the JVM running this code. */
        public fun currentJavaExecutable(): String =
            Path.of(System.getProperty("java.home"), "bin", "java").toString()

        /** Default initial heap for managed test servers. */
        public const val DEFAULT_MINIMUM_HEAP: String = "512M"

        /** Default maximum heap for managed test servers. */
        public const val DEFAULT_MAXIMUM_HEAP: String = "1G"

        /**
         * Builds JVM arguments for a Paper-like server process.
         */
        public fun defaultJavaArguments(
            minimumHeap: String = DEFAULT_MINIMUM_HEAP,
            maximumHeap: String = DEFAULT_MAXIMUM_HEAP,
            aikarFlags: Boolean = true,
        ): List<String> {
            require(minimumHeap.isNotBlank()) { "Minimum heap cannot be blank." }
            require(maximumHeap.isNotBlank()) { "Maximum heap cannot be blank." }
            val heap = listOf("-Xms$minimumHeap", "-Xmx$maximumHeap")
            return if (aikarFlags) heap + AIKAR_FLAGS else heap
        }

        private val AIKAR_FLAGS: List<String> = listOf(
            "-XX:+UseG1GC",
            "-XX:+ParallelRefProcEnabled",
            "-XX:MaxGCPauseMillis=200",
            "-XX:+UnlockExperimentalVMOptions",
            "-XX:+DisableExplicitGC",
            "-XX:+AlwaysPreTouch",
            "-XX:G1NewSizePercent=30",
            "-XX:G1MaxNewSizePercent=40",
            "-XX:G1HeapRegionSize=8M",
            "-XX:G1ReservePercent=20",
            "-XX:G1HeapWastePercent=5",
            "-XX:G1MixedGCCountTarget=4",
            "-XX:InitiatingHeapOccupancyPercent=15",
            "-XX:G1MixedGCLiveThresholdPercent=90",
            "-XX:G1RSetUpdatingPauseTimePercent=5",
            "-XX:SurvivorRatio=32",
            "-XX:+PerfDisableSharedMem",
            "-XX:MaxTenuringThreshold=1",
            "-Dusing.aikars.flags=https://mcflags.emc.gs",
            "-Daikars.new.flags=true",
        )
    }
}
