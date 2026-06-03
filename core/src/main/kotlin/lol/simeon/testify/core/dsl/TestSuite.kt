package lol.simeon.testify.core.dsl

public data class TestSuite(
    public val name: String,
    public val scenarios: List<Scenario>,
)
