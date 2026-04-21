package com.example.template.account.itest

import com.example.template.application.notification.NotificationStore
import io.ktor.client.request.delete
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Orchestrator pattern: `DeleteAccountCascadeService` (core) runs two steps in order —
 * first a TX-wrapped cascade write (delete account + its products), then a post-commit
 * notification. The TX and the notification are NOT in the same transaction.
 *
 *  - happy: both writes commit, then NotificationStore receives the event;
 *  - not-found: nothing is written, no notification is sent.
 */
class DeleteAccountCascadeITest {
    @BeforeTest
    fun resetNotifications() {
        NotificationStore.clear()
    }

    @Test
    fun `delete cascades to products and emits post-commit notification`() = runAccountHttpScenario {
        seedAccount(accountId = "acc-del-1", displayName = "Doomed Account")
        seedProduct(productId = "prod-a", name = "Alpha", ownerAccountId = "acc-del-1")
        seedProduct(productId = "prod-b", name = "Beta", ownerAccountId = "acc-del-1")
        seedAccount(accountId = "acc-survivor", displayName = "Survivor")
        seedProduct(productId = "prod-c", name = "Gamma", ownerAccountId = "acc-survivor")

        val response = client.delete("/accounts/acc-del-1")
        assertEquals(HttpStatusCode.OK, response.status)
        assertResponseTemplate(response.bodyAsText(), "responses/delete_account_cascade_expected.json")

        // TX part committed: account and its products are gone, unrelated data is intact.
        assertEquals(0, countRows(ACCOUNT_BY_ID, "acc-del-1"))
        assertEquals(0, countRows(PRODUCTS_BY_OWNER, "acc-del-1"))
        assertEquals(1, countRows(ACCOUNT_BY_ID, "acc-survivor"))
        assertEquals(1, countRows(PRODUCTS_BY_OWNER, "acc-survivor"))

        // Post-commit notification was emitted — this is the non-TX side effect.
        val events = NotificationStore.all()
        assertEquals(1, events.count { it.accountId == "acc-del-1" })
        assertEquals(2, events.single { it.accountId == "acc-del-1" }.productsArchived)
    }

    @Test
    fun `delete of missing account returns 404 and does NOT notify`() = runAccountHttpScenario {
        val response = client.delete("/accounts/acc-missing")
        assertErrorStatus(response, HttpStatusCode.NotFound)

        assertTrue(NotificationStore.all().none { it.accountId == "acc-missing" })
    }

    private companion object {
        private const val ACCOUNT_BY_ID = "SELECT COUNT(*) FROM account WHERE account_id = ?"
        private const val PRODUCTS_BY_OWNER = "SELECT COUNT(*) FROM product WHERE owner_account_id = ?"
    }
}
