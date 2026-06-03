package lol.simeon.testify.core.report

import kotlinx.serialization.Serializable

@Serializable
public data class SuiteReport(
    public val suiteName: String,
    public val scenarios: List<ScenarioReport>,
    public val totalDurationMillis: Long,
) {
    public val passed: Boolean get() = scenarios.all { it.passed }
}
