package lol.simeon.testify.suite.discovery

import java.io.File
import java.net.URLClassLoader
import lol.simeon.testify.core.dsl.TestSuite
import lol.simeon.testify.core.dsl.TestifySuite

public class SuiteLoader(
    private val classpath: List<File> = emptyList(),
) {
    public fun load(explicitClasses: List<String>): List<TestSuite> {
        val loader = classLoader()
        val explicit = explicitClasses.filter { it.isNotBlank() }.map { loadClassSuite(loader, it) }
        val services = java.util.ServiceLoader.load(TestifySuite::class.java, loader)
            .map { it.suite() }
            .toList()
        return (explicit + services).distinctBy { it.name }
    }

    private fun classLoader(): ClassLoader =
        if (classpath.isEmpty()) {
            Thread.currentThread().contextClassLoader
        } else {
            URLClassLoader(
                classpath.map { it.toURI().toURL() }.toTypedArray(),
                Thread.currentThread().contextClassLoader,
            )
        }

    private fun loadClassSuite(loader: ClassLoader, className: String): TestSuite {
        val type = Class.forName(className, true, loader)
        val instance = runCatching { type.getField("INSTANCE").get(null) }.getOrNull()
            ?: type.getDeclaredConstructor().apply { isAccessible = true }.newInstance()
        require(instance is TestifySuite) {
            "Suite class '$className' must implement ${TestifySuite::class.qualifiedName}."
        }
        return instance.suite()
    }
}
