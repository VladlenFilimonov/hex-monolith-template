package com.example.template.account.itest

import io.ktor.client.request.delete
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.install
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.request.receiveText
import io.ktor.server.response.respond
import io.ktor.server.routing.post
import io.ktor.server.routing.routing
import kotlinx.coroutines.runBlocking
import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Integration test for the `account-out` webhook adapter. A stub HTTP server on an ephemeral
 * port stands in for the external system; we configure the app with that stub's URL and
 * verify the adapter posts the JSON event after the TX commits.
 */
class HttpWebhookAccountDeletionITest {
    @Test
    fun `HTTP webhook adapter posts account-deleted event to configured URL`() {
        val capturedBodies = ConcurrentLinkedQueue<String>()
        val stubServer = embeddedServer(Netty, port = 0, host = "127.0.0.1") {
            install(ContentNegotiation) { json() }
            routing {
                post("/webhook") {
                    capturedBodies.add(call.receiveText())
                    call.respond(HttpStatusCode.OK)
                }
            }
        }
        stubServer.start(wait = false)
        val stubPort = runBlocking { stubServer.engine.resolvedConnectors().first().port }
        val webhookUrl = "http://127.0.0.1:$stubPort/webhook"

        try {
            runAccountHttpScenario(
                configOverrides = mapOf("app.notification.accountDeletedWebhookUrl" to webhookUrl),
            ) {
                seedAccount(accountId = "acc-webhook-1", displayName = "Webhook Target")
                seedProduct(productId = "prod-w", name = "Widget", ownerAccountId = "acc-webhook-1")

                val response = client.delete("/accounts/acc-webhook-1")
                assertEquals(HttpStatusCode.OK, response.status)
            }

            assertEquals(1, capturedBodies.size, "Expected exactly one webhook delivery")
            val body = capturedBodies.first()
            assertTrue(body.contains("\"event\":\"account.deleted\""), "Missing event field: $body")
            assertTrue(body.contains("\"accountId\":\"acc-webhook-1\""), "Missing accountId: $body")
            assertTrue(body.contains("\"productsArchived\":1"), "Missing productsArchived: $body")
        } finally {
            stubServer.stop(gracePeriodMillis = 100, timeoutMillis = 500)
        }
    }
}
