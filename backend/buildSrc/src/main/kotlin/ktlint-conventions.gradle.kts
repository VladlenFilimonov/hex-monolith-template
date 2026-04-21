plugins {
    id("org.jlleitschuh.gradle.ktlint")
}

ktlint {
    android.set(false)
    verbose.set(true)
    filter {
        exclude("**/build/**")
    }
}

val ktlintFormat = tasks.named("ktlintFormat")
tasks.matching { it.name == "compileKotlin" || it.name == "compileTestKotlin" }.configureEach {
    dependsOn(ktlintFormat)
}
