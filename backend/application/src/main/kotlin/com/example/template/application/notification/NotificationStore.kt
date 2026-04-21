package com.example.template.application.notification

import java.time.Instant
import java.util.concurrent.ConcurrentLinkedQueue

/**
 * Process-wide, in-memory sink for fire-and-forget notifications. In a real system this
 * would be a message broker or external service; the template uses an in-memory queue so
 * integration tests can assert post-commit side effects without extra infrastructure.
 */
object NotificationStore {
    private val events = ConcurrentLinkedQueue<AccountDeletedEvent>()

    fun record(event: AccountDeletedEvent) {
        events.add(event)
    }

    fun all(): List<AccountDeletedEvent> = events.toList()

    fun clear() {
        events.clear()
    }
}

data class AccountDeletedEvent(val accountId: String, val productsArchived: Int, val at: Instant)
