package com.example.template.account.itest

import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Sign-up runs two steps inside ONE JOOQ transaction:
 *   step 1: CreateAccountService validates displayName → saves account row (inside TX)
 *   step 2: CreateProductService  validates productName → saves product row (inside TX)
 *
 * When step 2 fails, the already-executed step-1 insert must roll back (no orphan account).
 * When step 1 fails, step 2 must never run (no orphan product, nothing happens at all).
 */
class SignUpCrossBcTransactionITest {
    @Test
    fun `happy path -- both steps commit together`() = runAccountHttpScenario {
        val response = signUp("requests/signup_full.json")
        assertEquals(HttpStatusCode.Created, response.status)
        assertResponseTemplate(response.bodyAsText(), "responses/signup_created_expected.json")

        assertEquals(1, countRows(ACCOUNTS_BY_DISPLAY_NAME, "Bob Signup"))
        assertEquals(1, countRows(PRODUCTS_BY_NAME, "Bob's First Widget"))
    }

    @Test
    fun `rollback -- step 2 (product) fails AFTER step 1 (account) already wrote to the DB`() = runAccountHttpScenario {
        // Pre-condition: no such account yet.
        assertEquals(0, countRows(ACCOUNTS_BY_DISPLAY_NAME, "Rollback Ruth"))

        // displayName is valid, so step 1 (CreateAccountService) PASSES validation
        // and the INSERT is executed inside the TX. Then step 2 (CreateProductService)
        // rejects "   " in ProductName.of() and returns Result.Err — triggering rollback.
        val response = signUp("requests/signup_invalid_product.json")

        assertEquals(HttpStatusCode.BadRequest, response.status)
        val body = response.bodyAsText()
        // The error code proves we FAILED IN STEP 2 (product), not step 1.
        assertTrue(
            body.contains("PRODUCT_VALIDATION_NAME_REQUIRED"),
            "Expected product-step validation error, got: $body",
        )

        // Step 1's insert was executed against the TX — but the TX rolled back, so no row survives.
        assertEquals(0, countRows(ACCOUNTS_BY_DISPLAY_NAME, "Rollback Ruth"))
    }

    @Test
    fun `short-circuit -- step 1 (account) fails, step 2 (product) never runs`() = runAccountHttpScenario {
        val response = signUp("requests/signup_invalid_account.json")

        assertEquals(HttpStatusCode.BadRequest, response.status)
        val body = response.bodyAsText()
        // Error code proves we failed in STEP 1 (account) — step 2 was never reached.
        assertTrue(
            body.contains("ACCOUNT_VALIDATION_DISPLAY_NAME_REQUIRED"),
            "Expected account-step validation error, got: $body",
        )

        // Neither side persisted anything.
        assertEquals(0, countRows(PRODUCTS_BY_NAME, "Valid Widget"))
    }

    private companion object {
        private const val ACCOUNTS_BY_DISPLAY_NAME = "SELECT COUNT(*) FROM account WHERE display_name = ?"
        private const val PRODUCTS_BY_NAME = "SELECT COUNT(*) FROM product WHERE name = ?"
    }
}

private suspend fun AccountHttpScenarioContext.signUp(bodyResource: String): HttpResponse = client.post("/signup") {
    contentType(ContentType.Application.Json)
    setBody(readResourceText(bodyResource))
}
