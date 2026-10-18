package lol.simeon.testify.harness.logging

import java.time.Duration
import java.util.concurrent.TimeUnit
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

/**
 * Captured server output across every run of one managed server.
 *
 * [startRun] marks where the current run begins: [awaitLineContaining] and [currentRunLines] only see lines from
 * that point on, while [lines] keeps the full history.
 */
internal class ServerLogBuffer {
    private val lock = ReentrantLock()
    private val changed = lock.newCondition()
    private val lines = mutableListOf<String>()
    private var runStart = 0

    fun append(line: String) {
        lock.withLock {
            lines += line
            changed.signalAll()
        }
    }

    fun startRun() {
        lock.withLock { runStart = lines.size }
    }

    fun lines(): List<String> = lock.withLock { lines.toList() }

    fun currentRunLines(): List<String> = lock.withLock { lines.subList(runStart, lines.size).toList() }

    fun awaitLineContaining(fragment: String, timeout: Duration): String? {
        val deadline = System.nanoTime() + timeout.toNanos()
        lock.withLock {
            while (true) {
                lines.subList(runStart, lines.size)
                    .firstOrNull { it.contains(fragment, ignoreCase = true) }
                    ?.let { return it }
                val remainingMillis = (deadline - System.nanoTime()) / NANOS_PER_MILLI
                if (remainingMillis <= 0) {
                    return null
                }
                changed.await(remainingMillis, TimeUnit.MILLISECONDS)
            }
        }
    }

    private companion object {
        private const val NANOS_PER_MILLI = 1_000_000L
    }
}
