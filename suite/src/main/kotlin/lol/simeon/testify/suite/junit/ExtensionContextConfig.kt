package lol.simeon.testify.suite.junit

import lol.simeon.testify.core.model.MinecraftVersion
import lol.simeon.testify.core.model.ServerAddress
import org.junit.jupiter.api.extension.ExtensionContext

internal fun ExtensionContext.resolveConfig(): TestifyConfig {
    val annotation = requiredTestMethod.getAnnotation(TestifyServer::class.java)
        ?: requiredTestClass.getAnnotation(TestifyServer::class.java)
    return if (annotation == null) {
        TestifyConfig()
    } else {
        TestifyConfig(
            address = ServerAddress(annotation.host, annotation.port),
            version = MinecraftVersion.parse(annotation.version),
            botNamePrefix = annotation.botNamePrefix,
        )
    }
}
