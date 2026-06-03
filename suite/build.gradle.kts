plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
    application
}

dependencies {
    api(project(":core"))
    api(platform(libs.junit.bom))
    api(libs.junit.jupiter.api)
    implementation(project(":client"))
    implementation(project(":protocol"))
    implementation(project(":server-harness"))
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.picocli)
}

application {
    mainClass.set("lol.simeon.testify.suite.cli.TestifyCliKt")
}
