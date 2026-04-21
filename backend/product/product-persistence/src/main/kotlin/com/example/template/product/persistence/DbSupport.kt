package com.example.template.product.persistence

import com.example.template.commons.db.DbContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.withContext

internal suspend fun <T> dbQuery(block: () -> T): T {
    val context = currentCoroutineContext()
    return if (context[DbContext] != null) {
        block()
    } else {
        withContext(Dispatchers.IO) { block() }
    }
}
