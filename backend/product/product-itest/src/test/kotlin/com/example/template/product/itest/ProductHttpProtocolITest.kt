package com.example.template.product.itest

import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import kotlin.test.Test
import kotlin.test.assertEquals

class ProductHttpProtocolITest {
    @Test
    fun `product routes validate cross-BC account existence`() = runProductHttpScenario {
        seedAccount(accountId = "acc-owner-1", displayName = "Owner Account")

        val createFull = createProduct("requests/create_product_full.json")
        assertEquals(HttpStatusCode.Created, createFull.status)
        assertResponseTemplate(createFull.bodyAsText(), "responses/product_created_expected.json")

        val createMissingAccount = createProduct("requests/create_product_missing_account.json")
        assertErrorStatus(createMissingAccount, HttpStatusCode.BadRequest)

        val list = listProducts()
        assertEquals(HttpStatusCode.OK, list.status)

        val getMissing = getProduct("prod-missing")
        assertErrorStatus(getMissing, HttpStatusCode.NotFound)
    }
}
