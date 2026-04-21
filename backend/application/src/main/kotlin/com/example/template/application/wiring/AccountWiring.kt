package com.example.template.application.wiring

import com.example.template.account.core.port.inbound.CreateAccountUseCase
import com.example.template.account.core.port.inbound.DeleteAccountCascadeUseCase
import com.example.template.account.core.port.inbound.GetAccountUseCase
import com.example.template.account.core.port.inbound.ListAccountsUseCase
import com.example.template.account.core.port.outbound.AccountIdGenerator
import com.example.template.account.core.port.outbound.AccountNotificationPort
import com.example.template.account.core.port.outbound.DeleteAccountWithProductsPort
import com.example.template.account.core.service.DeleteAccountCascadeService
import com.example.template.account.core.service.GetAccountService
import com.example.template.account.core.service.ListAccountsService
import com.example.template.account.persistence.JooqAccountRepository
import com.example.template.application.db.TransactionRunner
import com.example.template.application.wiring.transactional.TransactionalCreateAccountUseCase
import com.example.template.commons.clock.Clock
import org.jooq.DSLContext

data class AccountWiring(
    val createAccountUseCase: CreateAccountUseCase,
    val getAccountUseCase: GetAccountUseCase,
    val listAccountsUseCase: ListAccountsUseCase,
    val deleteAccountCascadeUseCase: DeleteAccountCascadeUseCase,
)

fun buildAccountModule(
    dsl: DSLContext,
    transactionRunner: TransactionRunner,
    clock: Clock,
    accountIdGenerator: AccountIdGenerator,
    deleteAccountWithProductsPort: DeleteAccountWithProductsPort,
    accountNotificationPort: AccountNotificationPort,
): AccountWiring {
    val accountRepository = JooqAccountRepository(dsl)
    return AccountWiring(
        createAccountUseCase = TransactionalCreateAccountUseCase(
            transactionRunner = transactionRunner,
            accountIdGenerator = accountIdGenerator,
            clock = clock,
        ),
        getAccountUseCase = GetAccountService(accountRepository),
        listAccountsUseCase = ListAccountsService(accountRepository),
        deleteAccountCascadeUseCase = DeleteAccountCascadeService(
            deletePort = deleteAccountWithProductsPort,
            notificationPort = accountNotificationPort,
        ),
    )
}
