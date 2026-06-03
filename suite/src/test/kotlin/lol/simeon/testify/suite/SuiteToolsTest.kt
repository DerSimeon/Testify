package lol.simeon.testify.suite

import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import lol.simeon.testify.core.report.StepReport
import lol.simeon.testify.core.report.StepStatus
import lol.simeon.testify.core.report.SuiteReport
import lol.simeon.testify.suite.discovery.SuiteLoader
import lol.simeon.testify.suite.reporting.JUnitXmlReport

class SuiteToolsTest {
    @Test
    fun `suite loader loads explicit TestifySuite class`() {
        val suites = SuiteLoader().load(listOf(ExampleSuite::class.qualifiedName!!))

        assertEquals("example", suites.single().name)
    }

    @Test
    fun `junit xml report renders failures`() {
        val report = SuiteReport(
            suiteName = "example",
            scenarios = listOf(
                lol.simeon.testify.core.report.ScenarioReport(
                    name = "scenario",
                    steps = listOf(StepReport("step", StepStatus.FAILED, 5, "bad < value")),
                    durationMillis = 5,
                ),
            ),
            totalDurationMillis = 5,
        )

        val xml = JUnitXmlReport.render(report)

        assertContains(xml, "tests=\"1\"")
        assertContains(xml, "failures=\"1\"")
        assertContains(xml, "bad &lt; value")
    }
}
