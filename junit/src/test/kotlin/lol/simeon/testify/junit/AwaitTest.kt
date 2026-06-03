package lol.simeon.testify.junit

import java.time.Duration
import kotlin.test.Test
import kotlin.test.assertFailsWith

class AwaitTest {
    @Test
    fun `waits until a condition becomes true`() {
        var attempts = 0

        Await(pollInterval = Duration.ofMillis(1)).until("third attempt", Duration.ofSeconds(1)) {
            attempts += 1
            attempts == 3
        }
    }

    @Test
    fun `throws an assertion error on timeout`() {
        assertFailsWith<AssertionError> {
            Await(pollInterval = Duration.ofMillis(1)).until("never", Duration.ofMillis(10)) {
                false
            }
        }
    }

    @Test
    fun `retries assertions until they pass`() {
        var attempts = 0

        Await(pollInterval = Duration.ofMillis(1)).untilAsserted("eventual assertion", Duration.ofSeconds(1)) {
            attempts += 1
            if (attempts < 2) {
                throw AssertionError("not yet")
            }
        }
    }

    @Test
    fun `times out assertions that keep failing`() {
        assertFailsWith<AssertionError> {
            Await(pollInterval = Duration.ofMillis(1)).untilAsserted("failing assertion", Duration.ofMillis(10)) {
                throw AssertionError("still failing")
            }
        }
    }
}
