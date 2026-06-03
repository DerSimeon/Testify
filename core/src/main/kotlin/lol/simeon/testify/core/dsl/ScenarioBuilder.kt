package lol.simeon.testify.core.dsl

import java.time.Duration

public class ScenarioBuilder internal constructor(
    private val name: String,
) {
    private val steps = mutableListOf<ScenarioStep>()

    public fun step(
        name: String,
        timeout: Duration = Duration.ofSeconds(10),
        action: ScenarioContext.() -> Unit,
    ): Unit {
        require(timeout.toMillis() > 0) { "Step timeout must be positive." }
        steps += ScenarioStep(name, timeout, action)
    }

    internal fun build(): Scenario {
        require(name.isNotBlank()) { "Scenario name cannot be blank." }
        require(steps.isNotEmpty()) { "Scenario '$name' must declare at least one step." }
        return Scenario(name, steps.toList())
    }
}
