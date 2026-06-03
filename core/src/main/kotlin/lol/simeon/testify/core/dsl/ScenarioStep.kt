package lol.simeon.testify.core.dsl

import java.time.Duration

public data class ScenarioStep(
    public val name: String,
    public val timeout: Duration,
    public val action: ScenarioContext.() -> Unit,
)
