import org.jetbrains.intellij.platform.gradle.IntelliJPlatformType
import org.jetbrains.intellij.platform.gradle.TestFrameworkType

plugins {
    id("java")
    id("org.jetbrains.intellij.platform")
}

group = "io.github.donquixote"
version = "0.1.0"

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
    testLogging {
        showStandardStreams = true
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
    }
}
