package com.example.template.account.itest

import com.example.template.application.module
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.config.ApplicationConfig
import io.ktor.server.config.MapApplicationConfig
import io.ktor.server.testing.testApplication
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.longOrNull
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.testcontainers.DockerClientFactory
import org.testcontainers.containers.PostgreSQLContainer
import org.testcontainers.utility.DockerImageName
import java.io.InputStream
import java.sql.DriverManager
import java.util.Properties
import java.util.UUID
import kotlin.test.assertEquals

internal class AccountHttpScenarioContext(
    val client: HttpClient,
    private val dbJdbcUrl: String,
    private val dbUsername: String,
    private val dbPassword: String,
) {
    suspend fun seedAccount(accountId: String, displayName: String) {
        DriverManager.getConnection(dbJdbcUrl, dbUsername, dbPassword).use { connection ->
            connection.prepareStatement(readResourceText("db/init/seed_account.sql")).use { statement ->
                statement.setString(1, accountId)
                statement.setString(2, displayName)
                statement.executeUpdate()
            }
        }
    }

    suspend fun seedProduct(productId: String, name: String, ownerAccountId: String) {
        DriverManager.getConnection(dbJdbcUrl, dbUsername, dbPassword).use { connection ->
            connection.prepareStatement(readResourceText("db/init/seed_product.sql")).use { statement ->
                statement.setString(1, productId)
                statement.setString(2, name)
                statement.setString(3, ownerAccountId)
                statement.executeUpdate()
            }
        }
    }

    suspend fun createAccount(bodyResource: String): HttpResponse = client.post("/accounts") {
        contentType(ContentType.Application.Json)
        setBody(readResourceText(bodyResource))
    }

    suspend fun getAccount(accountId: String): HttpResponse = client.get("/accounts/$accountId")

    suspend fun listAccounts(): HttpResponse = client.get("/accounts")

    fun assertResponseTemplate(actualBody: String, templatePath: String) = assertResponseMatchesTemplate(actualBody, templatePath)

    fun countRows(sql: String, param: String): Int = DriverManager.getConnection(dbJdbcUrl, dbUsername, dbPassword).use { connection ->
        connection.prepareStatement(sql).use { statement ->
            statement.setString(1, param)
            statement.executeQuery().use { rs ->
                rs.next()
                rs.getInt(1)
            }
        }
    }
}

internal fun runAccountHttpScenario(configOverrides: Map<String, String> = emptyMap(), block: suspend AccountHttpScenarioContext.() -> Unit) {
    withIntegrationEnvironment { env ->
        val scenarioDb = env.createScenarioDatabase()
        try {
            val config = env.config(scenarioDb.jdbcUrl, configOverrides)
            testApplication {
                environment {
                    this.config = config
                }
                application {
                    module(config)
                }

                val health = client.get("/health")
                assertEquals(HttpStatusCode.OK, health.status)

                AccountHttpScenarioContext(
                    client = client,
                    dbJdbcUrl = scenarioDb.jdbcUrl,
                    dbUsername = env.postgres.username,
                    dbPassword = env.postgres.password,
                ).block()
            }
        } finally {
            runCatching { env.dropScenarioDatabase(scenarioDb.name) }
        }
    }
}

private data class ScenarioDatabase(val name: String, val jdbcUrl: String)

private data class IntegrationEnvironment(val postgres: PostgreSQLContainer<*>) {
    private val adminJdbcUrl: String = postgres.jdbcUrl.substringBeforeLast("/") + "/postgres"

    fun config(dbJdbcUrl: String, overrides: Map<String, String> = emptyMap()): ApplicationConfig {
        val base = mapOf(
            "app.db.jdbcUrl" to dbJdbcUrl,
            "app.db.user" to postgres.username,
            "app.db.password" to postgres.password,
        )
        return MapApplicationConfig(*(base + overrides).map { (k, v) -> k to v }.toTypedArray())
    }

    fun createScenarioDatabase(): ScenarioDatabase {
        val dbName = "itest_${UUID.randomUUID().toString().replace("-", "")}"
        DriverManager.getConnection(adminJdbcUrl, postgres.username, postgres.password).use { connection ->
            connection.createStatement().use { statement ->
                statement.execute("""CREATE DATABASE "$dbName"""")
            }
        }
        return ScenarioDatabase(
            name = dbName,
            jdbcUrl = postgres.jdbcUrl.substringBeforeLast("/") + "/$dbName",
        )
    }

    fun dropScenarioDatabase(dbName: String) {
        DriverManager.getConnection(adminJdbcUrl, postgres.username, postgres.password).use { connection ->
            connection.prepareStatement(
                "SELECT pg_terminate_backend(pid) FROM pg_stat_activity WHERE datname = ? AND pid <> pg_backend_pid()",
            ).use { statement ->
                statement.setString(1, dbName)
                statement.execute()
            }
            connection.createStatement().use { statement ->
                statement.execute("""DROP DATABASE IF EXISTS "$dbName"""")
            }
        }
    }
}

private fun withIntegrationEnvironment(block: (IntegrationEnvironment) -> Unit) {
    block(SharedIntegrationEnvironment.environment)
}

private object SharedIntegrationEnvironment {
    val environment: IntegrationEnvironment by lazy {
        assumeTrue(
            DockerClientFactory.instance().isDockerAvailable,
            "Docker is required for integration tests",
        )
        val properties = Properties()
        readResourceStream("infra/itest-containers.properties").use(properties::load)
        val postgresImage = properties.getRequired("postgres.image")
        val postgresDatabase = properties.getRequired("postgres.database")
        val postgresUsername = properties.getRequired("postgres.username")
        val postgresPassword = properties.getRequired("postgres.password")

        val postgres = PostgreSQLContainer(DockerImageName.parse(postgresImage))
            .withDatabaseName(postgresDatabase)
            .withUsername(postgresUsername)
            .withPassword(postgresPassword)
            .withReuse(true)
        postgres.start()
        Runtime.getRuntime().addShutdownHook(
            Thread {
                runCatching { postgres.stop() }
            },
        )
        IntegrationEnvironment(postgres = postgres)
    }
}

internal suspend fun assertErrorStatus(response: HttpResponse, expected: HttpStatusCode? = null) {
    val body = response.bodyAsText()
    if (expected != null) {
        assertEquals(expected, response.status, "Unexpected status with body: $body")
    }
    if (!body.trimStart().startsWith("{")) {
        error("Expected JSON error body, got: '$body'")
    }
    assertResponseMatchesTemplate(body, ERROR_RESPONSE_TEMPLATE_PATH)
}

private fun assertResponseMatchesTemplate(actualBody: String, templatePath: String) {
    val actualJson = Json.parseToJsonElement(actualBody)
    val expectedJson = Json.parseToJsonElement(readResourceText(templatePath))
    assertJsonContains(actualJson, expectedJson, "$")
}

private fun assertJsonContains(actual: JsonElement, expected: JsonElement, path: String) {
    when (expected) {
        is JsonObject -> {
            val actualObject = actual as? JsonObject ?: error("Expected object at $path")
            expected.forEach { (key, expectedValue) ->
                val actualValue = actualObject[key] ?: error("Missing key '$key' at $path")
                assertJsonContains(actualValue, expectedValue, "$path.$key")
            }
        }

        is JsonArray -> {
            val actualArray = actual as? JsonArray ?: error("Expected array at $path")
            expected.forEachIndexed { index, expectedItem ->
                val matched = actualArray.any { actualItem ->
                    runCatching { assertJsonContains(actualItem, expectedItem, "$path[$index]") }.isSuccess
                }
                if (!matched) {
                    error("Expected array item at $path[$index] was not found")
                }
            }
        }

        is JsonPrimitive -> {
            val actualPrimitive = actual as? JsonPrimitive ?: error("Expected primitive at $path")
            val expectedToken = expected.contentOrNull
            if (expectedToken != null && matchesWildcard(expectedToken, actualPrimitive)) {
                return
            }
            assertEquals(expected.toString(), actualPrimitive.toString(), "Mismatch at $path")
        }
    }
}

private fun matchesWildcard(token: String, actual: JsonPrimitive): Boolean = when (token) {
    "{{ANY_VALUE}}" -> true
    "{{ANY_STRING}}" -> actual.isString
    "{{ANY_OR_NULL}}" -> actual == JsonNull || actual.isString
    "{{ANY_NUMBER}}" -> actual.longOrNull != null || actual.doubleOrNull != null
    "{{ANY_BOOL}}" -> actual.booleanOrNull != null
    else -> false
}

internal fun readResourceText(path: String): String = readResourceStream(path).bufferedReader().use { it.readText() }

private fun readResourceStream(path: String): InputStream = checkNotNull(Thread.currentThread().contextClassLoader.getResourceAsStream(path)) {
    "Missing test resource: $path"
}

private fun Properties.getRequired(key: String): String = getProperty(key) ?: error("Missing required infra property: $key")

private const val ERROR_RESPONSE_TEMPLATE_PATH = "responses/error_response_expected.json"
