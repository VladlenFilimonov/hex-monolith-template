package com.example.template.commons.db

import kotlin.coroutines.CoroutineContext

object DbContext : CoroutineContext.Element, CoroutineContext.Key<DbContext> {
    override val key: CoroutineContext.Key<DbContext> = this
}
