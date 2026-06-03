package lol.simeon.testify.suite.reporting

import lol.simeon.testify.core.report.StepStatus
import lol.simeon.testify.core.report.SuiteReport

public object JUnitXmlReport {
    public fun render(report: SuiteReport): String {
        val testCount = report.scenarios.sumOf { it.steps.size }
        val failureCount = report.scenarios.sumOf { scenario ->
            scenario.steps.count { it.status == StepStatus.FAILED || it.status == StepStatus.TIMED_OUT }
        }
        return buildString {
            appendLine("""<?xml version="1.0" encoding="UTF-8"?>""")
            val suiteName = report.suiteName.escapeXml()
            val totalSeconds = seconds(report.totalDurationMillis)
            appendLine(
                """<testsuite name="$suiteName" """ +
                    """tests="$testCount" failures="$failureCount" time="$totalSeconds">""",
            )
            report.scenarios.forEach { scenario ->
                scenario.steps.forEach { step ->
                    val scenarioName = scenario.name.escapeXml()
                    val stepName = step.name.escapeXml()
                    val stepSeconds = seconds(step.durationMillis)
                    appendLine("""  <testcase classname="$scenarioName" name="$stepName" time="$stepSeconds">""")
                    if (step.status != StepStatus.PASSED) {
                        val type = if (step.status == StepStatus.TIMED_OUT) "timeout" else "failure"
                        appendLine("""    <failure type="$type">${step.message.orEmpty().escapeXml()}</failure>""")
                    }
                    appendLine("  </testcase>")
                }
            }
            appendLine("</testsuite>")
        }
    }

    private fun seconds(millis: Long): String = "%.3f".format(millis / 1000.0)

    private fun String.escapeXml(): String =
        replace("&", "&amp;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
}
