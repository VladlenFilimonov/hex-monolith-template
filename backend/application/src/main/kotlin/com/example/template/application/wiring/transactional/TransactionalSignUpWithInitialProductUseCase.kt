package com.example.template.application.wiring.transactional

import com.example.template.account.core.port.inbound.CreateAccountCommand
import com.example.template.account.core.port.outbound.AccountIdGenerator
import com.example.template.account.core.port.outbound.AccountRepository
import com.example.template.account.core.service.CreateAccountService
import com.example.template.account.persistence.JooqAccountRepository
import com.example.template.application.SignUpCommand
import com.example.template.application.SignUpResult
import com.example.template.application.SignUpWithInitialProductUseCase
import com.example.template.application.db.TransactionRunner
import com.example.template.commons.clock.Clock
import com.example.template.commons.result.Result
import com.example.template.commons.value.AccountId
import com.example.template.product.core.port.inbound.CreateProductCommand
import com.example.template.product.core.port.outbound.AccountLookupPort
import com.example.template.product.core.port.outbound.ProductIdGenerator
import com.example.template.product.core.service.CreateProductService
import com.example.template.product.persistence.JooqProductRepository

/**
 * Cross-BC transactional boundary. Both the account insert and the product insert run under
 * the same JOOQ transaction. If step 2 fails (validation error, DB error), step 1 rolls back —
 * no orphan account is left behind.
 *
 * The AccountLookupPort used by CreateProductService here MUST see the just-inserted account,
 * so we wire an in-TX lookup bound to `txDsl` — not the production ProductAccountGateway which
 * uses the outer DSL and would miss uncommitted writes.
 */
class TransactionalSignUpWithInitialProductUseCase(
    private val transactionRunner: TransactionRunner,
    private val accountIdGenerator: AccountIdGenerator,
    private val productIdGenerator: ProductIdGenerator,
    private val clock: Clock,
) : SignUpWithInitialProductUseCase {
    override suspend fun signUp(command: SignUpCommand): Result<SignUpResult> = transactionRunner.run { txDsl ->
        val txAccountRepository = JooqAccountRepository(txDsl)
        val accountService = CreateAccountService(
            accountRepository = txAccountRepository,
            accountIdGenerator = accountIdGenerator,
            clock = clock,
        )
        val accountView = when (val accountResult = accountService.create(CreateAccountCommand(displayName = command.displayName))) {
            is Result.Ok -> accountResult.value
            is Result.Err -> return@run Result.Err(accountResult.error)
        }

        val productService = CreateProductService(
            productRepository = JooqProductRepository(txDsl),
            productIdGenerator = productIdGenerator,
            accountLookupPort = InTxAccountLookupPort(txAccountRepository),
            clock = clock,
        )
        val productResult = productService.create(
            CreateProductCommand(
                name = command.productName,
                ownerAccountId = accountView.accountId,
            ),
        )
        val productView = when (productResult) {
            is Result.Ok -> productResult.value
            is Result.Err -> return@run Result.Err(productResult.error)
        }

        Result.Ok(
            SignUpResult(
                accountId = accountView.accountId,
                productId = productView.productId,
            ),
        )
    }

    private class InTxAccountLookupPort(private val repository: AccountRepository) : AccountLookupPort {
        override suspend fun exists(accountId: AccountId): Boolean = repository.exists(accountId)
    }
}
