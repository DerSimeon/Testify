package lol.simeon.testify.core.report

import kotlinx.serialization.Serializable

@Serializable
public data class ScenarioReport(
    public val name: String,
    public val steps: List<StepReport>,
    public val durationMillis: Long,
) {
    public val passed: Boolean get() = steps.all { it.status == StepStatus.PASSED }
}
