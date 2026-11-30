plugins {
    alias(libs.plugins.kotlin.jvm)
}

group = "lol.simeon.testify.samples"
version = "1.0.0"

dependencies {
    compileOnly(libs.paper.api)
    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testImplementation(libs.testify.junit)
    testRuntimeOnly(libs.junit.platform.launcher)
}

kotlin {
    jvmToolchain(25)
}

tasks.jar {
    archiveBaseName.set("paper-command-plugin")
    archiveVersion.set("")
    duplicatesStrategy = org.gradle.api.file.DuplicatesStrategy.EXCLUDE
    from({
        configurations.runtimeClasspath.get()
            .filter { it.isFile }
            .map { zipTree(it) }
    })
}

tasks.test {
    useJUnitPlatform()
    dependsOn(tasks.jar)
    testLogging {
        events("failed", "skipped")
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
    }
    systemProperty(
        "testify.realTests",
        providers.gradleProperty("testify.realTests")
            .orElse(providers.environmentVariable("TESTIFY_REAL_TESTS"))
            .orElse("false")
            .get(),
    )
    providers.gradleProperty("testify.version").orNull?.let { systemProperty("testify.version", it) }
    providers.gradleProperty("testify.startupTimeout").orNull?.let { systemProperty("testify.startupTimeout", it) }
}

// One task per version so `realTests` runs every version at once; the configuration cache lets them run in parallel.
val realTestVersions = listOf("1.21.11", "26.1.2", "26.2", "26.3")
val realTestTasks = realTestVersions.map { minecraftVersion ->
    tasks.register<Test>("realTest-$minecraftVersion") {
        description = "Runs the real Paper sample tests on Minecraft $minecraftVersion."
        group = "verification"
        testClassesDirs = sourceSets.test.get().output.classesDirs
        classpath = sourceSets.test.get().runtimeClasspath
        useJUnitPlatform()
        dependsOn(tasks.jar)
        testLogging {
            events("failed", "skipped")
            exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
        }
        systemProperty("testify.realTests", "true")
        systemProperty("testify.version", minecraftVersion)
        outputs.upToDateWhen { false }
    }
}

tasks.register("realTests") {
    description = "Runs the real Paper sample tests on every supported version in parallel."
    group = "verification"
    dependsOn(realTestTasks)
}
