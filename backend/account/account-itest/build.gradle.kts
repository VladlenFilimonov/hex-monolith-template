plugins {
    id("db-conventions")
    id("itest-conventions")
    id("ktor-conventions")
}

dependencies {
    testImplementation(project(":application"))
    testImplementation(project(":account:account-core"))
    testImplementation(project(":account:account-in"))
    testImplementation(project(":account:account-persistence"))
    testImplementation(project(":product:product-persistence"))
}
