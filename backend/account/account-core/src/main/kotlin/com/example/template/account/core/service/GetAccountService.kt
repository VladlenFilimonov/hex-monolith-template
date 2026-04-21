package com.example.template.account.core.service

import com.example.template.account.core.port.inbound.AccountView
import com.example.template.account.core.port.inbound.GetAccountCommand
import com.example.template.account.core.port.inbound.GetAccountUseCase
import com.example.template.account.core.port.outbound.AccountRepository
import com.example.template.commons.error.ErrorCodes
import com.example.template.commons.error.NotFoundError
import com.example.template.commons.result.Result
import com.example.template.commons.result.err
import com.example.template.commons.result.ok
import com.example.template.commons.value.AccountId
import org.slf4j.LoggerFactory

class GetAccountService(private val accountRepository: AccountRepository) : GetAccountUseCase {
    override suspend fun get(command: GetAccountCommand): Result<AccountView> {
        val accountId = when (val parsed = AccountId.of(command.accountId)) {
            is Result.Ok -> parsed.value
            is Result.Err -> return err(parsed.error)
        }

        val account = accountRepository.findById(accountId)
        if (account == null) {
            logger.warn("GetAccount failed accountId={} reason=not_found", accountId.value)
            return err(NotFoundError("Account not found", ErrorCodes.ACCOUNT_NOT_FOUND))
        }

        return AccountView(
            accountId = account.accountId.value,
            displayName = account.displayName.value,
            createdAt = account.createdAt,
        ).ok()
    }

    private companion object {
        private val logger = LoggerFactory.getLogger(GetAccountService::class.java)
    }
}
