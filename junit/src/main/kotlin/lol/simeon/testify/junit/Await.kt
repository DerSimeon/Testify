package lol.simeon.testify.junit

import java.time.Duration

public class Await(
    private val defaultTimeout: Duration = Duration.ofSeconds(10),
    private val pollInterval: Duration = Duration.ofMillis(50),
) {
    public fun until(description: String, timeout: Duration = defaultTimeout, condition: () -> Boolean): Unit {
        val deadline = System.nanoTime() + timeout.toNanos()
        while (System.nanoTime() < deadline) {
            if (condition()) {
                return
            }
            Thread.sleep(pollInterval.toMillis())
        }
        throw AssertionError("Timed out after $timeout while waiting for $description.")
    }

    public fun untilAsserted(description: String, timeout: Duration = defaultTimeout, assertion: () -> Unit): Unit {
        var lastFailure: AssertionError? = null
        until(description, timeout) {
            try {
                assertion()
                lastFailure = null
                true
            } catch (failure: AssertionError) {
                lastFailure = failure
                false
            }
        }
        lastFailure?.let { throw it }
    }
}
