plugins {
    id("db-conventions")
    id("itest-conventions")
    id("ktor-conventions")
}

dependencies {
    testImplementation(project(":application"))
    testImplementation(project(":product:product-core"))
    testImplementation(project(":product:product-in"))
    testImplementation(project(":product:product-persistence"))
}
