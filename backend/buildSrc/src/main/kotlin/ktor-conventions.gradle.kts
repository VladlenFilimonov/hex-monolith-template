plugins {
    kotlin("jvm")
    kotlin("plugin.serialization")
    id("ktlint-conventions")
}

repositories {
    mavenCentral()
}

val ktorVersion: String by project
val slf4jVersion: String by project
val logbackVersion: String by project

dependencies {
    implementation(platform("io.ktor:ktor-bom:$ktorVersion"))
    implementation("org.slf4j:slf4j-api:$slf4jVersion")
    implementation("io.ktor:ktor-server-core")
    implementation("io.ktor:ktor-server-netty")
    implementation("io.ktor:ktor-server-call-logging")
    implementation("io.ktor:ktor-server-content-negotiation")
    implementation("io.ktor:ktor-server-status-pages")
    implementation("io.ktor:ktor-serialization-kotlinx-json")
    implementation("io.ktor:ktor-server-config-yaml")

    runtimeOnly("ch.qos.logback:logback-classic:$logbackVersion")

    testImplementation(kotlin("test"))
    testImplementation("io.ktor:ktor-server-test-host")
}
