import org.jetbrains.intellij.platform.gradle.IntelliJPlatformType
import org.jetbrains.intellij.platform.gradle.TestFrameworkType

plugins {
    id("java")
    id("org.jetbrains.intellij.platform")
}

group = "io.github.donquixote"
// Version from the git tag (v1.2.3 → 1.2.3). Between tags or with uncommitted changes, git describe adds a suffix
// (0.2.0-3-gabc1234, 0.2.0-dirty), which ends up in the zip's name: only a zip with a plain number is a release.
val gitVersion = providers.exec {
    commandLine("git", "describe", "--tags", "--match", "v[0-9]*", "--dirty")
    isIgnoreExitValue = true
}.standardOutput.asText.map { it.trim().removePrefix("v") }
version = gitVersion.get().ifEmpty { "0.0.0-dev" }

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(21)
    }
}

dependencies {
    intellijPlatform {
        // Compile against the PhpStorm version you run. The first build downloads it (~1 GB).
        phpstorm("2026.1.4")
        // Optional dependencies (see plugin.xml): each language's support only loads when its plugin is installed.
        bundledPlugin("com.jetbrains.php")
        bundledPlugin("com.jetbrains.twig")
        bundledPlugin("JavaScript")
        testFramework(TestFrameworkType.Platform)
    }
    testImplementation("junit:junit:4.13.2")
    // The platform test framework still needs JUnit 4 + the opentest4j classes at runtime.
    testRuntimeOnly("org.opentest4j:opentest4j:1.3.0")
}

intellijPlatform {
    pluginConfiguration {
        version = project.version.toString()
        ideaVersion {
            sinceBuild = "261"
            untilBuild = provider { null }
        }
    }
    // Only useful for plugins with settings pages full of text; slows the build down a lot.
    buildSearchableOptions = false
    // ./gradlew verifyPlugin: checks binary compatibility against real IDE builds (downloads them).
    pluginVerification {
        ides {
            create(IntelliJPlatformType.PhpStorm, "2026.1.4")
        }
    }
}

tasks.test {
    // ./gradlew test -Dcodeblockarcs.dumpPsi=true prints the PSI tree of each test sample.
    systemProperty("codeblockarcs.dumpPsi", System.getProperty("codeblockarcs.dumpPsi") ?: "false")
    // ./gradlew test --tests '*RenderTest' -Dcodeblockarcs.render=<directory> writes PNGs of rendered samples.
    System.getProperty("codeblockarcs.render")?.let { systemProperty("codeblockarcs.render", it) }
    // ./gradlew test --tests '*ExamplesInspectionTest' -Dcodeblockarcs.inspectExamples=<directory> [-Dcodeblockarcs.inspectReport=<file>]
    // prints the inspection problems of the exported prototype samples (see spec/examples.md).
    for (p in listOf("codeblockarcs.inspectExamples", "codeblockarcs.inspectReport")) {
        System.getProperty(p)?.let { systemProperty(p, it) }
    }
    // The examples are not inputs of the task, so Gradle would skip it as up to date.
    if (System.getProperty("codeblockarcs.inspectExamples") != null) {
        outputs.upToDateWhen { false }
    }
    testLogging {
        showStandardStreams = true
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
    }
}
