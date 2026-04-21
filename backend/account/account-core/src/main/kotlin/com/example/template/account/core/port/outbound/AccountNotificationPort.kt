package com.example.template.account.core.port.outbound

import com.example.template.commons.value.AccountId

/**
 * Fire-and-forget notification port. Called AFTER the TX has committed, so it is fine
 * for this port to use its own out-of-TX transport (log, message broker, HTTP, etc.).
 * Failure here must not undo the already-committed deletion.
 */
interface AccountNotificationPort {
    suspend fun notifyAccountDeleted(accountId: AccountId, productsArchived: Int)
}
