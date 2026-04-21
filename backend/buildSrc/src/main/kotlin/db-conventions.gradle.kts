plugins {
    id("core-conventions")
}

val hikariVersion: String by project
val flywayVersion: String by project
val jooqVersion: String by project
val postgresVersion: String by project

dependencies {
    implementation("com.zaxxer:HikariCP:$hikariVersion")
    implementation("org.flywaydb:flyway-core:$flywayVersion")
    runtimeOnly("org.flywaydb:flyway-database-postgresql:$flywayVersion")
    implementation("org.jooq:jooq:$jooqVersion")
    runtimeOnly("org.postgresql:postgresql:$postgresVersion")
}
