plugins {
    id("ktor-conventions")
    id("db-conventions")
    application
}

dependencies {
    implementation(project(":commons"))

    implementation(project(":account:account-core"))
    implementation(project(":account:account-in"))
    implementation(project(":account:account-out"))
    implementation(project(":account:account-persistence"))

    implementation(project(":product:product-core"))
    implementation(project(":product:product-in"))
    implementation(project(":product:product-persistence"))
}

application {
    mainClass.set("com.example.template.application.ApplicationKt")
}
