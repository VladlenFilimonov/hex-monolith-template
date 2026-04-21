package com.example.template.account.core.port.inbound

import com.example.template.commons.result.Result
import java.time.Instant

interface CreateAccountUseCase {
    suspend fun create(command: CreateAccountCommand): Result<AccountView>
}

interface GetAccountUseCase {
    suspend fun get(command: GetAccountCommand): Result<AccountView>
}

interface ListAccountsUseCase {
    suspend fun list(command: ListAccountsCommand): Result<List<AccountView>>
}

data class CreateAccountCommand(val displayName: String?)

data class GetAccountCommand(val accountId: String?)

data class ListAccountsCommand(val limit: Int? = null)

data class AccountView(val accountId: String, val displayName: String, val createdAt: Instant)
