package lol.simeon.testify.core.dsl

public fun testSuite(name: String, block: TestSuiteBuilder.() -> Unit): TestSuite =
    TestSuiteBuilder(name).apply(block).build()
