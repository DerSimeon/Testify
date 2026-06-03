package lol.simeon.testify.core.dsl

public data class Scenario(
    public val name: String,
    public val steps: List<ScenarioStep>,
)
