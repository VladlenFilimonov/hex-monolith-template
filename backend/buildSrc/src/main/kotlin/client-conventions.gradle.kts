plugins {
    kotlin("jvm")
    kotlin("plugin.serialization")
    id("ktlint-conventions")
}

repositories {
    mavenCentral()
}

val ktorVersion: String by project

dependencies {
    implementation(platform("io.ktor:ktor-bom:$ktorVersion"))
    implementation("io.ktor:ktor-client-core")
    implementation("io.ktor:ktor-client-cio")
    implementation("io.ktor:ktor-client-content-negotiation")
    implementation("io.ktor:ktor-client-logging")
    implementation("io.ktor:ktor-serialization-kotlinx-json")
    implementation("io.ktor:ktor-http")
}
