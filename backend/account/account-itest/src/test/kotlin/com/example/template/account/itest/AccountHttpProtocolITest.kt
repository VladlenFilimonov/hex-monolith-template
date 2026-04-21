package com.example.template.account.itest

import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import kotlin.test.Test
import kotlin.test.assertEquals

class AccountHttpProtocolITest {
    @Test
    fun `account routes use real core and adapters`() = runAccountHttpScenario {
        seedAccount(accountId = "acc-seed-1", displayName = "Seed Account")

        val createFull = createAccount("requests/create_account_full.json")
        assertEquals(HttpStatusCode.Created, createFull.status)
        assertResponseTemplate(createFull.bodyAsText(), "responses/account_created_expected.json")

        val createInvalid = createAccount("requests/create_account_missing_display_name.json")
        assertErrorStatus(createInvalid, HttpStatusCode.BadRequest)

        val list = listAccounts()
        assertEquals(HttpStatusCode.OK, list.status)
        assertResponseTemplate(list.bodyAsText(), "responses/account_list_contains.json")

        val getSeeded = getAccount("acc-seed-1")
        assertEquals(HttpStatusCode.OK, getSeeded.status)

        val getMissing = getAccount("acc-missing")
        assertErrorStatus(getMissing, HttpStatusCode.NotFound)
    }
}
