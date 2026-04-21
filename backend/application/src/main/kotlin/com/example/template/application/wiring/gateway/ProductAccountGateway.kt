package com.example.template.application.wiring.gateway

import com.example.template.account.core.port.inbound.GetAccountCommand
import com.example.template.account.core.port.inbound.GetAccountUseCase
import com.example.template.commons.result.Result
import com.example.template.commons.value.AccountId
import com.example.template.product.core.port.outbound.AccountLookupPort

/**
 * Cross-BC adapter: implements product's outbound port by delegating to the account BC's UseCase.
 * One port method = one UseCase call.
 */
class ProductAccountGateway(private val getAccountUseCase: GetAccountUseCase) : AccountLookupPort {
    override suspend fun exists(accountId: AccountId): Boolean = when (getAccountUseCase.get(GetAccountCommand(accountId = accountId.value))) {
        is Result.Ok -> true
        is Result.Err -> false
    }
}
