package lol.simeon.testify.core.report

import kotlinx.serialization.Serializable

@Serializable
public data class StepReport(
    public val name: String,
    public val status: StepStatus,
    public val durationMillis: Long,
    public val message: String? = null,
)
