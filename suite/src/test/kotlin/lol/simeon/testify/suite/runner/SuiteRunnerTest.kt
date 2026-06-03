package lol.simeon.testify.suite.runner

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import lol.simeon.testify.core.dsl.testSuite
import lol.simeon.testify.core.model.MinecraftVersion
import lol.simeon.testify.core.model.ServerAddress
import lol.simeon.testify.core.report.StepStatus
import org.junit.jupiter.api.io.TempDir

class SuiteRunnerTest {
    @TempDir
    lateinit var reportDir: File

    @Test
    fun `runner executes passing scenarios and writes reports`() {
        val suite = testSuite("runner pass") {
            scenario("scenario") {
                step("assert") {
                    expectEquals(2, 1 + 1)
                }
            }
        }

        val report = runner().run(suite)

        assertTrue(report.passed)
        assertEquals(StepStatus.PASSED, report.scenarios.single().steps.single().status)
        assertTrue(File(reportDir, "runner_pass.json").isFile)
        assertTrue(File(reportDir, "runner_pass.xml").isFile)
    }

    @Test
    fun `runner stops a scenario after the first failing step`() {
        val suite = testSuite("runner fail") {
            scenario("scenario") {
                step("fail") {
                    expect(false, "boom")
                }
                step("skip") {
                    error("must not run")
                }
            }
        }

        val report = runner().run(suite)

        assertEquals(false, report.passed)
        assertEquals(1, report.scenarios.single().steps.size)
        assertEquals(StepStatus.FAILED, report.scenarios.single().steps.single().status)
    }

    private fun runner(): SuiteRunner =
        SuiteRunner(
            address = ServerAddress("127.0.0.1", 1),
            version = MinecraftVersion.V1_21_11,
            botNamePrefix = "Run",
            reportDir = reportDir,
        )
}
