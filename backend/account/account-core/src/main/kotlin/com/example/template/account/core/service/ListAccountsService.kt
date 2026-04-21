package com.example.template.account.core.service

import com.example.template.account.core.port.inbound.AccountView
import com.example.template.account.core.port.inbound.ListAccountsCommand
import com.example.template.account.core.port.inbound.ListAccountsUseCase
import com.example.template.account.core.port.outbound.AccountRepository
import com.example.template.commons.result.Result
import com.example.template.commons.result.err
import com.example.template.commons.result.ok
import com.example.template.commons.value.ListLimit

class ListAccountsService(private val accountRepository: AccountRepository) : ListAccountsUseCase {
    override suspend fun list(command: ListAccountsCommand): Result<List<AccountView>> {
        val limit = when (val parsed = ListLimit.of(command.limit)) {
            is Result.Ok -> parsed.value
            is Result.Err -> return err(parsed.error)
        }

        return accountRepository.findRecent(limit.value)
            .map { account ->
                AccountView(
                    accountId = account.accountId.value,
                    displayName = account.displayName.value,
                    createdAt = account.createdAt,
                )
            }
            .ok()
    }
}
