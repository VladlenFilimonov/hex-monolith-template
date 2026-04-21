package com.example.template.account.core.port.outbound

import com.example.template.commons.result.Result
import com.example.template.commons.value.AccountId

/**
 * Transactional side-effect port: deletes the account and cascades into the product BC
 * in a single DB transaction. Implemented in `application/wiring/transactional/` where
 * the TX boundary lives.
 */
interface DeleteAccountWithProductsPort {
    suspend fun deleteWithProducts(accountId: AccountId): Result<DeleteAccountWithProductsOutcome>
}

data class DeleteAccountWithProductsOutcome(val productsArchived: Int)
