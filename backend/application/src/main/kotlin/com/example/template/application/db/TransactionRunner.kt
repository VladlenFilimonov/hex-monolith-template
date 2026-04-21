package com.example.template.application.db

import com.example.template.commons.db.DbContext
import com.example.template.commons.result.Result
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.jooq.DSLContext
import org.jooq.impl.DSL

interface TransactionRunner {
    suspend fun <T> run(block: suspend (DSLContext) -> T): T
}

/**
 * JOOQ commits on normal return, rolls back on thrown exception. For UseCases that return
 * `Result.Err` on a domain failure (validation etc.), we must translate the Err into a
 * thrown exception so JOOQ rolls back, then unwrap back to the Err at the boundary — so
 * callers still see a normal `Result` return value.
 */
class JooqTransactionRunner(private val dsl: DSLContext) : TransactionRunner {
    override suspend fun <T> run(block: suspend (DSLContext) -> T): T = withContext(Dispatchers.IO + DbContext) {
        try {
            dsl.transactionResult { config ->
                val txDsl = DSL.using(config)
                runBlocking {
                    val result = block(txDsl)
                    if (result is Result.Err) throw RollbackOnErrSignal(result)
                    result
                }
            }
        } catch (signal: RollbackOnErrSignal) {
            @Suppress("UNCHECKED_CAST")
            signal.err as T
        }
    }

    private class RollbackOnErrSignal(val err: Result.Err) : RuntimeException()
}
