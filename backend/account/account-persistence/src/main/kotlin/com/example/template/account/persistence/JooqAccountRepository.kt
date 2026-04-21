package com.example.template.account.persistence

import com.example.template.account.core.domain.model.Account
import com.example.template.account.core.domain.value.AccountDisplayName
import com.example.template.account.core.port.outbound.AccountRepository
import com.example.template.commons.result.Result
import com.example.template.commons.value.AccountId
import org.jooq.DSLContext
import org.slf4j.LoggerFactory
import java.time.ZoneOffset

class JooqAccountRepository(private val dsl: DSLContext) : AccountRepository {
    override suspend fun save(account: Account) {
        logger.info("AccountRepository.save accountId={}", account.accountId.value)
        dbQuery {
            dsl.insertInto(ACCOUNTS)
                .set(ACCOUNT_ID, account.accountId.value)
                .set(ACCOUNT_DISPLAY_NAME, account.displayName.value)
                .set(ACCOUNT_CREATED_AT, account.createdAt.atOffset(ZoneOffset.UTC))
                .execute()
        }
    }

    override suspend fun findById(accountId: AccountId): Account? {
        logger.info("AccountRepository.findById accountId={}", accountId.value)
        val record = dbQuery {
            dsl.select(ACCOUNT_ID, ACCOUNT_DISPLAY_NAME, ACCOUNT_CREATED_AT)
                .from(ACCOUNTS)
                .where(ACCOUNT_ID.eq(accountId.value))
                .fetchOne()
        } ?: return null
        return record.toAccount()
    }

    override suspend fun exists(accountId: AccountId): Boolean {
        val count = dbQuery {
            dsl.selectCount()
                .from(ACCOUNTS)
                .where(ACCOUNT_ID.eq(accountId.value))
                .fetchOne(0, Int::class.java) ?: 0
        }
        return count > 0
    }

    override suspend fun deleteById(accountId: AccountId): Boolean {
        logger.info("AccountRepository.deleteById accountId={}", accountId.value)
        return dbQuery {
            dsl.deleteFrom(ACCOUNTS)
                .where(ACCOUNT_ID.eq(accountId.value))
                .execute() > 0
        }
    }

    override suspend fun findRecent(limit: Int): List<Account> {
        if (limit <= 0) {
            return emptyList()
        }
        logger.info("AccountRepository.findRecent limit={}", limit)
        val records = dbQuery {
            dsl.select(ACCOUNT_ID, ACCOUNT_DISPLAY_NAME, ACCOUNT_CREATED_AT)
                .from(ACCOUNTS)
                .orderBy(ACCOUNT_CREATED_AT.desc())
                .limit(limit)
                .fetch()
        }
        return records.mapNotNull { it.toAccount() }
    }

    private fun org.jooq.Record.toAccount(): Account? {
        val id = when (val parsed = AccountId.of(get(ACCOUNT_ID))) {
            is Result.Ok -> parsed.value
            is Result.Err -> return null
        }
        val displayName = when (val parsed = AccountDisplayName.of(get(ACCOUNT_DISPLAY_NAME))) {
            is Result.Ok -> parsed.value
            is Result.Err -> return null
        }
        val createdAt = get(ACCOUNT_CREATED_AT)?.toInstant() ?: return null
        return Account(accountId = id, displayName = displayName, createdAt = createdAt)
    }

    private companion object {
        private val logger = LoggerFactory.getLogger(JooqAccountRepository::class.java)
    }
}
