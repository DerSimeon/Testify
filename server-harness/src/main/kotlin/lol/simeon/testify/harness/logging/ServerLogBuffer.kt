package lol.simeon.testify.harness.logging

import java.time.Duration
import java.util.concurrent.TimeUnit
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

internal class ServerLogBuffer {
    private val lock = ReentrantLock()
    private val changed = lock.newCondition()
    private val lines = mutableListOf<String>()

    fun append(line: String) {
        lock.withLock {
            lines += line
            changed.signalAll()
        }
    }

    fun lines(): List<String> = lock.withLock { lines.toList() }

    fun awaitLineContaining(fragment: String, timeout: Duration): String? {
        val deadline = System.nanoTime() + timeout.toNanos()
        lock.withLock {
            while (true) {
                lines.firstOrNull { it.contains(fragment, ignoreCase = true) }?.let { return it }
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
