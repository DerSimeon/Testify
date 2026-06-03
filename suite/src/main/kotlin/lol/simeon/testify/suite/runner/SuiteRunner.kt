package lol.simeon.testify.suite.runner

import java.io.File
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import lol.simeon.testify.client.MinecraftClient
import lol.simeon.testify.core.bot.BotController
import lol.simeon.testify.core.dsl.Scenario
import lol.simeon.testify.core.dsl.ScenarioContext
import lol.simeon.testify.core.dsl.TestSuite
import lol.simeon.testify.core.model.BotProfile
import lol.simeon.testify.core.model.MinecraftVersion
import lol.simeon.testify.core.model.ServerAddress
import lol.simeon.testify.core.model.StatusResponse
import lol.simeon.testify.core.report.ScenarioReport
import lol.simeon.testify.core.report.StepReport
import lol.simeon.testify.core.report.StepStatus
import lol.simeon.testify.core.report.SuiteReport
import lol.simeon.testify.suite.reporting.JUnitXmlReport

public class SuiteRunner(
    private val address: ServerAddress,
    private val version: MinecraftVersion,
    private val botNamePrefix: String,
    private val reportDir: File,
    private val client: MinecraftClient = MinecraftClient(),
) {
    public fun run(suite: TestSuite): SuiteReport {
        val suiteStarted = System.nanoTime()
        val reports = suite.scenarios.mapIndexed { index, scenario ->
            runScenario(index + 1, scenario)
        }
        val report = SuiteReport(
            suiteName = suite.name,
            scenarios = reports,
            totalDurationMillis = elapsedMillis(suiteStarted),
        )
        writeReports(report)
        printSummary(report)
        return report
    }

    private fun runScenario(index: Int, scenario: Scenario): ScenarioReport {
        val started = System.nanoTime()
        val bot = client.bot(address, version, BotProfile(botName(index)))
        val status = runCatching { client.status(address, version) }.getOrNull()
        val context = RunnerScenarioContext(bot, status)
        val steps = mutableListOf<StepReport>()
        for (step in scenario.steps) {
            val result = runStep(context, step.name, step.timeout.toMillis()) {
                step.action(context)
            }
            steps += result
            if (result.status != StepStatus.PASSED) {
                break
            }
        }
        bot.close()
        return ScenarioReport(
            name = scenario.name,
            steps = steps,
            durationMillis = elapsedMillis(started),
        )
    }

    private fun runStep(
        context: RunnerScenarioContext,
        name: String,
        timeoutMillis: Long,
        action: () -> Unit,
    ): StepReport {
        val started = System.nanoTime()
        val executor = Executors.newSingleThreadExecutor { runnable ->
            Thread(runnable, "testify-step-$name").apply { isDaemon = true }
        }
        val future = executor.submit(Callable { action() })
        return try {
            future.get(timeoutMillis, TimeUnit.MILLISECONDS)
            StepReport(name, StepStatus.PASSED, elapsedMillis(started))
        } catch (_: java.util.concurrent.TimeoutException) {
            future.cancel(true)
            context.bot.close()
            StepReport(name, StepStatus.TIMED_OUT, elapsedMillis(started), "Step timed out after ${timeoutMillis}ms.")
        } catch (failure: Throwable) {
            StepReport(
                name = name,
                status = StepStatus.FAILED,
                durationMillis = elapsedMillis(started),
                message = failure.cause?.message ?: failure.message ?: failure::class.simpleName,
            )
        } finally {
            executor.shutdownNow()
        }
    }

    private fun writeReports(report: SuiteReport) {
        reportDir.mkdirs()
        File(reportDir, "${safeFileName(report.suiteName)}.json").writeText(json.encodeToString(report))
        File(reportDir, "${safeFileName(report.suiteName)}.xml").writeText(JUnitXmlReport.render(report))
    }

    private fun printSummary(report: SuiteReport) {
        val status = if (report.passed) "PASS" else "FAIL"
        println("$status ${report.suiteName} in ${report.totalDurationMillis}ms")
        report.scenarios.forEach { scenario ->
            val scenarioStatus = if (scenario.passed) "PASS" else "FAIL"
            println("  $scenarioStatus ${scenario.name} (${scenario.durationMillis}ms)")
            scenario.steps.forEach { step ->
                println("    ${step.status} ${step.name} (${step.durationMillis}ms)")
                step.message?.let { println("      $it") }
            }
        }
    }

    private fun botName(index: Int): String {
        val suffix = index.toString().padStart(2, '0')
        return (botNamePrefix.take(MAX_BOT_NAME_LENGTH - suffix.length) + suffix).padEnd(3, '0')
    }

    private fun elapsedMillis(started: Long): Long =
        TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started)

    private fun safeFileName(value: String): String =
        value.replace(Regex("[^A-Za-z0-9_.-]"), "_")

    private class RunnerScenarioContext(
        override val bot: BotController,
        override val status: StatusResponse?,
    ) : ScenarioContext

    private companion object {
        private const val MAX_BOT_NAME_LENGTH = 16
    }
}

private val json = Json {
    prettyPrint = true
}
