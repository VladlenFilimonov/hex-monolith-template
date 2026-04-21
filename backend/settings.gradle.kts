import java.util.*

val versionsFile = file("gradle/dependencies.versions.properties")
val dependencyVersions = Properties().apply {
    if (versionsFile.isFile) {
        versionsFile.inputStream().use(::load)
    } else {
        error("Missing dependency versions file: ${versionsFile.absolutePath}")
    }
}

gradle.beforeProject {
    dependencyVersions.forEach { (key, value) ->
        extra[key.toString()] = value.toString()
    }
}

rootProject.name = "backend"

include(":commons")
include(":application")

include(":account:account-core")
include(":account:account-in")
include(":account:account-out")
include(":account:account-persistence")
include(":account:account-itest")

include(":product:product-core")
include(":product:product-in")
include(":product:product-persistence")
include(":product:product-itest")
