plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
}

dependencies {
    api(project(":core"))
    api(project(":client"))
    api(project(":server-harness"))
    api(project(":helper-plugin"))
    api(platform(libs.junit.bom))
    api(libs.junit.jupiter.api)
    implementation(libs.kotlinx.serialization.json)
}
