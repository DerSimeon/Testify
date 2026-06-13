plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
}

dependencies {
    api(project(":core"))
    compileOnly(libs.paper.api)
    implementation(libs.kotlinx.serialization.json)
}

tasks.jar {
    duplicatesStrategy = org.gradle.api.file.DuplicatesStrategy.EXCLUDE
    from({
        configurations.runtimeClasspath.get()
            .map { dependency -> if (dependency.isDirectory) dependency else zipTree(dependency) }
    })
}
