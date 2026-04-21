package com.example.template.account.core.service

import com.example.template.account.core.port.inbound.DeleteAccountCascadeCommand
import com.example.template.account.core.port.inbound.DeleteAccountCascadeResult
import com.example.template.account.core.port.inbound.DeleteAccountCascadeUseCase
import com.example.template.account.core.port.outbound.AccountNotificationPort
import com.example.template.account.core.port.outbound.DeleteAccountWithProductsPort
import com.example.template.commons.result.Result
import com.example.template.commons.result.err
import com.example.template.commons.result.ok
import com.example.template.commons.value.AccountId
import org.slf4j.LoggerFactory

/**
 * Core orchestrator: owns the step order "first the transactional cascade, then the non-TX
 * notification". Splits business decisions (what to do on failure, when to notify) away from
 * infrastructure (the TX boundary, the transport). Aggregates two outbound ports:
 *
 *   - [DeleteAccountWithProductsPort] — TX-wrapped write action (implemented in
 *     `application/wiring/transactional/`)
 *   - [AccountNotificationPort] — fire-and-forget side effect fired ONLY after the TX committed
 *
 * If the TX step fails, notification is NOT sent — there is nothing to announce.
 */
class DeleteAccountCascadeService(private val deletePort: DeleteAccountWithProductsPort, private val notificationPort: AccountNotificationPort) :
    DeleteAccountCascadeUseCase {
    override suspend fun delete(command: DeleteAccountCascadeCommand): Result<DeleteAccountCascadeResult> {
        val accountId = when (val parsed = AccountId.of(command.accountId)) {
            is Result.Ok -> parsed.value
            is Result.Err -> return err(parsed.error)
        }

        // Step 1: transactional cascade (account + products deleted together)
        val outcome = when (val result = deletePort.deleteWithProducts(accountId)) {
            is Result.Ok -> result.value
            is Result.Err -> {
                logger.info("DeleteAccountCascade aborted accountId={} reason={}", accountId.value, result.error.code)
                return err(result.error)
            }
        }

        // Step 2: post-commit notification (outside the TX). A failure here does NOT roll
        // back the deletion — the account is already gone in the database.
        logger.info("DeleteAccountCascade committed accountId={} productsArchived={}", accountId.value, outcome.productsArchived)
        notificationPort.notifyAccountDeleted(accountId, outcome.productsArchived)

        return DeleteAccountCascadeResult(
            accountId = accountId.value,
            productsArchived = outcome.productsArchived,
        ).ok()
    }

    private companion object {
        private val logger = LoggerFactory.getLogger(DeleteAccountCascadeService::class.java)
    }
}
