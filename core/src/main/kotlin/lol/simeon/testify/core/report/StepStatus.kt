package lol.simeon.testify.core.report

import kotlinx.serialization.Serializable

@Serializable
public enum class StepStatus {
    PASSED,
    FAILED,
    TIMED_OUT,
}
