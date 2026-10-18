package lol.simeon.testify.suite.junit

@Target(AnnotationTarget.CLASS, AnnotationTarget.FUNCTION)
@Retention(AnnotationRetention.RUNTIME)
public annotation class TestifyServer(
    public val host: String = "localhost",
    public val port: Int = 25565,
    /** Minecraft version; the JVM system property `testify.version`, when set and non-blank, overrides it. */
    public val version: String = "26.3",
    public val botNamePrefix: String = "Testify",
)
