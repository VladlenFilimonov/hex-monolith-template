import java.util.*

plugins {
    `kotlin-dsl`
}

repositories {
    gradlePluginPortal()
    mavenCentral()
}

val versionsFile = rootDir.resolve("../gradle/dependencies.versions.properties")
val dependencyVersions = Properties().apply {
    if (versionsFile.isFile) {
        versionsFile.inputStream().use(::load)
    } else {
        error("Missing dependency versions file: ${versionsFile.absolutePath}")
    }
}
val kotlinVersion = dependencyVersions.getProperty("kotlinVersion")
    ?: error("Missing kotlinVersion in ${versionsFile.absolutePath}")
val ktlintPluginVersion = dependencyVersions.getProperty("ktlintPluginVersion")
    ?: error("Missing ktlintPluginVersion in ${versionsFile.absolutePath}")

dependencies {
    implementation("org.jetbrains.kotlin:kotlin-gradle-plugin:$kotlinVersion")
    implementation("org.jetbrains.kotlin:kotlin-serialization:$kotlinVersion")
    implementation("org.jlleitschuh.gradle:ktlint-gradle:$ktlintPluginVersion")
}
