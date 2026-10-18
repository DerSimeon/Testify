import org.gradle.api.plugins.JavaPluginExtension
import org.gradle.api.publish.PublishingExtension
import org.gradle.api.publish.maven.MavenPublication
import org.gradle.jvm.tasks.Jar
import org.gradle.jvm.toolchain.JavaLanguageVersion
import org.gradle.jvm.toolchain.JavaToolchainService
import org.gradle.plugins.signing.SigningExtension
import org.jetbrains.kotlin.gradle.dsl.ExplicitApiMode
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    base
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.detekt) apply false
    alias(libs.plugins.dokka)
    alias(libs.plugins.kover)
    alias(libs.plugins.binary.compatibility.validator)
}

group = "lol.simeon"
version = "1.2.0"

dependencies {
    kover(project(":core"))
    kover(project(":protocol"))
    kover(project(":client"))
    kover(project(":suite"))
    kover(project(":server-harness"))
    kover(project(":helper-plugin"))
    kover(project(":junit"))
}

apiValidation {
    ignoredPackages.add("lol.simeon.testify.samples")
}

subprojects {
    group = rootProject.group
    version = rootProject.version

    apply(plugin = "org.jetbrains.kotlin.jvm")
    apply(plugin = "org.jetbrains.kotlin.plugin.serialization")
    apply(plugin = "io.gitlab.arturbosch.detekt")
    apply(plugin = "org.jetbrains.kotlinx.kover")
    apply(plugin = "org.jetbrains.dokka")
    apply(plugin = "maven-publish")
    apply(plugin = "signing")

    dependencies {
        "testImplementation"(platform(rootProject.libs.junit.bom))
        "testImplementation"(rootProject.libs.junit.jupiter)
        "testImplementation"(kotlin("test"))
        "testRuntimeOnly"(rootProject.libs.junit.platform.launcher)
    }

    extensions.configure<org.jetbrains.kotlin.gradle.dsl.KotlinJvmProjectExtension>("kotlin") {
        jvmToolchain(25)
        explicitApi = ExplicitApiMode.Strict
    }

    extensions.configure<JavaPluginExtension>("java") {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
        withSourcesJar()
    }

    val dokkaJavadocJar = tasks.register<Jar>("dokkaJavadocJar") {
        group = "documentation"
        description = "Packages Dokka HTML documentation for Maven Central javadoc artifacts."
        archiveClassifier.set("javadoc")
        dependsOn("dokkaGeneratePublicationHtml")
        from(layout.buildDirectory.dir("dokka/html"))
    }

    tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompile>().configureEach {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_21)
            freeCompilerArgs.addAll(
                "-Xjsr305=strict",
            )
        }
    }

    tasks.withType<Test>().configureEach {
        useJUnitPlatform()
        maxParallelForks = (Runtime.getRuntime().availableProcessors() / 2).coerceAtLeast(1)
        testLogging {
            events("failed", "skipped")
            exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
        }
    }

    configure<io.gitlab.arturbosch.detekt.extensions.DetektExtension> {
        buildUponDefaultConfig = true
        allRules = false
        config.setFrom(rootProject.files("config/detekt/detekt.yml"))
        parallel = true
    }

    tasks.withType<io.gitlab.arturbosch.detekt.Detekt>().configureEach {
        val javaToolchains = project.extensions.getByType<JavaToolchainService>()
        jdkHome.set(
            javaToolchains.launcherFor {
                languageVersion.set(JavaLanguageVersion.of(21))
            }.map { it.metadata.installationPath },
        )
        jvmTarget = "21"
        reports {
            xml.required.set(true)
            html.required.set(true)
            sarif.required.set(true)
            txt.required.set(false)
        }
    }

    tasks.withType<io.gitlab.arturbosch.detekt.Detekt>().configureEach {
        enabled = false
    }

    val detektCli = tasks.register<JavaExec>("detektCli") {
        val javaToolchains = project.extensions.getByType<JavaToolchainService>()
        val launcher = javaToolchains.launcherFor {
            languageVersion.set(JavaLanguageVersion.of(21))
        }
        val reports = layout.buildDirectory.dir("reports/detekt").get().asFile
        val sourceDirectories = listOf(
            layout.projectDirectory.dir("src/main/kotlin"),
            layout.projectDirectory.dir("src/test/kotlin"),
        )
        val inputs = sourceDirectories
            .filter { it.asFile.exists() }
            .joinToString(separator = ",") { it.asFile.absolutePath }
        group = "verification"
        description = "Runs detekt ${rootProject.libs.versions.detekt.get()} on JDK 21 for stable parser support."
        javaLauncher.set(launcher)
        classpath(
            configurations.named("detekt"),
            configurations.named("detektPlugins"),
        )
        mainClass.set("io.gitlab.arturbosch.detekt.cli.Main")
        args(
            "--input",
            inputs,
            "--config",
            rootProject.file("config/detekt/detekt.yml").absolutePath,
            "--build-upon-default-config",
            "--parallel",
            "--jvm-target",
            "21",
            "--jdk-home",
            launcher.get().metadata.installationPath.asFile.absolutePath,
            "--report",
            "xml:${reports.resolve("detekt.xml").absolutePath}",
            "--report",
            "html:${reports.resolve("detekt.html").absolutePath}",
            "--report",
            "sarif:${reports.resolve("detekt.sarif").absolutePath}",
        )
        // Without declared inputs Gradle treats the task as up to date after any earlier run and skips changed sources.
        this.inputs.files(sourceDirectories)
        this.inputs.file(rootProject.file("config/detekt/detekt.yml"))
        outputs.files(
            reports.resolve("detekt.xml"),
            reports.resolve("detekt.html"),
            reports.resolve("detekt.sarif"),
        )
        doFirst {
            reports.mkdirs()
        }
        onlyIf {
            inputs.isNotBlank()
        }
    }

    configure<PublishingExtension> {
        publications {
            create<MavenPublication>("mavenJava") {
                from(components["java"])
                artifact(dokkaJavadocJar)
                artifactId = "testify-${project.name}"
                pom {
                    name.set("Testify ${project.name}")
                    description.set("Minecraft plugin testing utilities for the Testify suite.")
                    url.set("https://github.com/DerSimeon/Testify")
                    licenses {
                        license {
                            name.set("Apache-2.0")
                            url.set("https://www.apache.org/licenses/LICENSE-2.0.txt")
                        }
                    }
                    developers {
                        developer {
                            id.set("simeon")
                            name.set("Simeon")
                        }
                    }
                    scm {
                        connection.set("scm:git:https://github.com/DerSimeon/Testify.git")
                        developerConnection.set("scm:git:ssh://git@github.com/DerSimeon/Testify.git")
                        url.set("https://github.com/DerSimeon/Testify")
                    }
                }
            }
        }
        repositories {
            maven {
                name = "release"
                val releaseUrl = providers.gradleProperty("testify.releaseRepositoryUrl")
                    .orElse(providers.environmentVariable("TESTIFY_RELEASE_REPOSITORY_URL"))
                    .orElse(
                        rootProject.layout.buildDirectory.dir("staging-repository")
                            .map { it.asFile.toURI().toString() },
                    )
                val releaseUri = uri(releaseUrl.get())
                url = releaseUri
                if (releaseUri.scheme != "file") {
                    credentials {
                        username = providers.gradleProperty("testify.releaseUsername")
                            .orElse(providers.environmentVariable("MAVEN_CENTRAL_USERNAME"))
                            .orNull
                        password = providers.gradleProperty("testify.releasePassword")
                            .orElse(providers.environmentVariable("MAVEN_CENTRAL_PASSWORD"))
                            .orNull
                    }
                }
            }
        }
    }

    val signingKey = providers.gradleProperty("signingInMemoryKey")
        .orElse(providers.environmentVariable("SIGNING_IN_MEMORY_KEY"))
    val signingPassword = providers.gradleProperty("signingInMemoryKeyPassword")
        .orElse(providers.environmentVariable("SIGNING_IN_MEMORY_KEY_PASSWORD"))

    extensions.configure<SigningExtension> {
        isRequired = signingKey.isPresent
        if (signingKey.isPresent) {
            useInMemoryPgpKeys(signingKey.get(), signingPassword.orNull)
            sign(extensions.getByType<PublishingExtension>().publications)
        }
    }

    tasks.named("check") {
        dependsOn(detektCli)
    }
}

kover {
    reports {
        filters {
            excludes {
                classes(
                    "*.BuildConfig",
                    "*.TestifyCliKt",
                    "*.suite.cli.*",
                )
            }
        }
        total {
            verify {
                rule("Minimum overall line coverage") {
                    minBound(90)
                }
            }
        }
    }
}

tasks.named("check") {
    dependsOn(subprojects.map { "${it.path}:apiCheck" })
    dependsOn("koverVerify")
}

tasks.register("docs") {
    group = "documentation"
    description = "Generates Dokka HTML documentation without wiring it into check."
    dependsOn("dokkaGenerateHtml")
}

tasks.register<Exec>("docsSiteInstall") {
    group = "documentation"
    description = "Installs the Docus documentation site dependencies."
    workingDir = layout.projectDirectory.dir("docs-site").asFile
    commandLine("yarn", "install", "--immutable")
}

tasks.register<Exec>("docsSiteBuild") {
    group = "documentation"
    description = "Builds the Docus documentation site."
    dependsOn("docsSiteInstall")
    workingDir = layout.projectDirectory.dir("docs-site").asFile
    commandLine("yarn", "build")
}
