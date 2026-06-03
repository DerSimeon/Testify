plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
}

dependencies {
    api(project(":core"))
    api(project(":protocol"))
    implementation(libs.slf4j.api)
    testImplementation(libs.kotlinx.coroutines.test)
}
