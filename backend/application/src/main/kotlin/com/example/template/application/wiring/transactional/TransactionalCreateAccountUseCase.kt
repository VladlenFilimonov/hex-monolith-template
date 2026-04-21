package com.example.template.application.wiring.transactional

import com.example.template.account.core.port.inbound.AccountView
import com.example.template.account.core.port.inbound.CreateAccountCommand
import com.example.template.account.core.port.inbound.CreateAccountUseCase
import com.example.template.account.core.port.outbound.AccountIdGenerator
import com.example.template.account.core.service.CreateAccountService
import com.example.template.account.persistence.JooqAccountRepository
import com.example.template.application.db.TransactionRunner
import com.example.template.commons.clock.Clock
import com.example.template.commons.result.Result

/**
 * Transaction-boundary wrapper. Zero business logic: opens a TX, instantiates the service
 * with repositories bound to the transactional DSL, delegates once, commits on success.
 */
class TransactionalCreateAccountUseCase(
    private val transactionRunner: TransactionRunner,
    private val accountIdGenerator: AccountIdGenerator,
    private val clock: Clock,
) : CreateAccountUseCase {
    override suspend fun create(command: CreateAccountCommand): Result<AccountView> = transactionRunner.run { txDsl ->
        val service = CreateAccountService(
            accountRepository = JooqAccountRepository(txDsl),
            accountIdGenerator = accountIdGenerator,
            clock = clock,
        )
        service.create(command)
    }
}
