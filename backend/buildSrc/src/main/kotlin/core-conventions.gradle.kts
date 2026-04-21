plugins {
    kotlin("jvm")
    `java-library`
    id("ktlint-conventions")
}

repositories {
    mavenCentral()
}

val slf4jVersion: String by project
val coroutinesVersion: String by project

dependencies {
    implementation("org.slf4j:slf4j-api:$slf4jVersion")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:$coroutinesVersion")
    testImplementation(kotlin("test"))
}
