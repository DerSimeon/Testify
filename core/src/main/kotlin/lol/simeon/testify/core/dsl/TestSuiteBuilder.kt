package lol.simeon.testify.core.dsl

public class TestSuiteBuilder internal constructor(
    private val name: String,
) {
    private val scenarios = mutableListOf<Scenario>()

    public fun scenario(name: String, block: ScenarioBuilder.() -> Unit): Unit {
        scenarios += ScenarioBuilder(name).apply(block).build()
    }

    internal fun build(): TestSuite {
        require(name.isNotBlank()) { "Suite name cannot be blank." }
        require(scenarios.isNotEmpty()) { "Suite '$name' must declare at least one scenario." }
        return TestSuite(name, scenarios.toList())
    }
}
