package com.example.template.account.core.service.generator

import com.example.template.account.core.port.outbound.AccountIdGenerator
import com.example.template.commons.result.Result
import com.example.template.commons.value.AccountId
import java.util.UUID

class UuidAccountIdGenerator : AccountIdGenerator {
    override fun next(): AccountId {
        val raw = "acc_${UUID.randomUUID().toString().replace("-", "")}"
        return when (val parsed = AccountId.of(raw)) {
            is Result.Ok -> parsed.value
            is Result.Err -> throw IllegalStateException(parsed.error.message)
        }
    }
}
