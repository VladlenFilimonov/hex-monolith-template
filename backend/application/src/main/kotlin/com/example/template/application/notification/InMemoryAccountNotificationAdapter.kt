package com.example.template.application.notification

import com.example.template.account.core.port.outbound.AccountNotificationPort
import com.example.template.commons.clock.Clock
import com.example.template.commons.value.AccountId
import org.slf4j.LoggerFactory

class InMemoryAccountNotificationAdapter(private val clock: Clock) : AccountNotificationPort {
    override suspend fun notifyAccountDeleted(accountId: AccountId, productsArchived: Int) {
        val event = AccountDeletedEvent(
            accountId = accountId.value,
            productsArchived = productsArchived,
            at = clock.now(),
        )
        NotificationStore.record(event)
        logger.info("notifyAccountDeleted accountId={} productsArchived={}", event.accountId, event.productsArchived)
    }

    private companion object {
        private val logger = LoggerFactory.getLogger(InMemoryAccountNotificationAdapter::class.java)
    }
}
