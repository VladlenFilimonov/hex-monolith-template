package com.example.template.product.core.port.outbound

import com.example.template.commons.value.AccountId

/**
 * Cross-BC outbound port: product does not know about the account bounded context.
 * An adapter (Gateway) in `application/wiring/gateway/` implements this port by delegating
 * to the account BC's UseCase.
 */
interface AccountLookupPort {
    suspend fun exists(accountId: AccountId): Boolean
}
