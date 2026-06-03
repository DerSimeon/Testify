package lol.simeon.testify.suite

import lol.simeon.testify.core.dsl.TestSuite
import lol.simeon.testify.core.dsl.TestifySuite
import lol.simeon.testify.core.dsl.testSuite

class ExampleSuite : TestifySuite {
    override fun suite(): TestSuite =
        testSuite("example") {
            scenario("noop") {
                step("pass") {}
            }
        }
}
