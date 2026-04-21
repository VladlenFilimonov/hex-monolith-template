package com.example.template.application.wiring.transactional

import com.example.template.account.core.port.outbound.DeleteAccountWithProductsOutcome
import com.example.template.account.core.port.outbound.DeleteAccountWithProductsPort
import com.example.template.account.persistence.JooqAccountRepository
import com.example.template.application.db.TransactionRunner
import com.example.template.commons.error.ErrorCodes
import com.example.template.commons.error.NotFoundError
import com.example.template.commons.result.Result
import com.example.template.commons.result.err
import com.example.template.commons.result.ok
import com.example.template.commons.value.AccountId
import com.example.template.product.persistence.JooqProductRepository

/**
 * Transactional cascade: account deletion + related product deletion commit or roll back
 * together. The orchestrator in `account-core` (`DeleteAccountCascadeService`) invokes this
 * port; post-TX notification is the orchestrator's concern, not ours.
 */
class TransactionalDeleteAccountWithProductsUseCase(private val transactionRunner: TransactionRunner) : DeleteAccountWithProductsPort {
    override suspend fun deleteWithProducts(accountId: AccountId): Result<DeleteAccountWithProductsOutcome> = transactionRunner.run { txDsl ->
        val accountRepository = JooqAccountRepository(txDsl)
        val productRepository = JooqProductRepository(txDsl)

        if (!accountRepository.exists(accountId)) {
            return@run err(NotFoundError("Account not found", ErrorCodes.ACCOUNT_NOT_FOUND))
        }
        val productsArchived = productRepository.deleteByOwner(accountId)
        accountRepository.deleteById(accountId)
        DeleteAccountWithProductsOutcome(productsArchived = productsArchived).ok()
    }
}
