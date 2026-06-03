package lol.simeon.testify.suite.junit

@Target(AnnotationTarget.CLASS, AnnotationTarget.FUNCTION)
@Retention(AnnotationRetention.RUNTIME)
public annotation class TestifyServer(
    public val host: String = "localhost",
    public val port: Int = 25565,
    public val version: String = "1.21.11",
    public val botNamePrefix: String = "Testify",
)
