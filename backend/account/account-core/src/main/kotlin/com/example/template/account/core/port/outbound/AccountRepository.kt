package com.example.template.account.core.port.outbound

import com.example.template.account.core.domain.model.Account
import com.example.template.commons.value.AccountId

interface AccountRepository {
    suspend fun save(account: Account)
    suspend fun findById(accountId: AccountId): Account?
    suspend fun exists(accountId: AccountId): Boolean
    suspend fun findRecent(limit: Int): List<Account>
    suspend fun deleteById(accountId: AccountId): Boolean
}

interface AccountIdGenerator {
    fun next(): AccountId
}
