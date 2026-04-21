package com.example.template.account.core.service

import com.example.template.account.core.domain.model.Account
import com.example.template.account.core.domain.value.AccountDisplayName
import com.example.template.account.core.port.inbound.AccountView
import com.example.template.account.core.port.inbound.CreateAccountCommand
import com.example.template.account.core.port.inbound.CreateAccountUseCase
import com.example.template.account.core.port.outbound.AccountIdGenerator
import com.example.template.account.core.port.outbound.AccountRepository
import com.example.template.commons.clock.Clock
import com.example.template.commons.result.Result
import com.example.template.commons.result.err
import com.example.template.commons.result.ok
import org.slf4j.LoggerFactory

class CreateAccountService(private val accountRepository: AccountRepository, private val accountIdGenerator: AccountIdGenerator, private val clock: Clock) :
    CreateAccountUseCase {
    override suspend fun create(command: CreateAccountCommand): Result<AccountView> {
        val displayName = when (val parsed = AccountDisplayName.of(command.displayName)) {
            is Result.Ok -> parsed.value
            is Result.Err -> return err(parsed.error)
        }

        val account = Account(
            accountId = accountIdGenerator.next(),
            displayName = displayName,
            createdAt = clock.now(),
        )

        logger.info("CreateAccount accountId={} displayName={}", account.accountId.value, account.displayName.value)
        accountRepository.save(account)

        return AccountView(
            accountId = account.accountId.value,
            displayName = account.displayName.value,
            createdAt = account.createdAt,
        ).ok()
    }

    private companion object {
        private val logger = LoggerFactory.getLogger(CreateAccountService::class.java)
    }
}
