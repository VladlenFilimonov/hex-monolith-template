package com.example.template.commons.coroutines

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.launch
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext

/**
 * Rule: when starting new coroutines from adapters or use cases, use this helper
 * to preserve trace/MDC context from the caller.
 */
suspend fun CoroutineScope.launchInherited(
    extraContext: CoroutineContext = EmptyCoroutineContext,
    start: CoroutineStart = CoroutineStart.DEFAULT,
    block: suspend CoroutineScope.() -> Unit,
): Job {
    val inherited = currentCoroutineContext() + extraContext
    return launch(inherited, start, block)
}
