package com.example.template.product.core.service.generator

import com.example.template.commons.result.Result
import com.example.template.commons.value.ProductId
import com.example.template.product.core.port.outbound.ProductIdGenerator
import java.util.UUID

class UuidProductIdGenerator : ProductIdGenerator {
    override fun next(): ProductId {
        val raw = "prod_${UUID.randomUUID().toString().replace("-", "")}"
        return when (val parsed = ProductId.of(raw)) {
            is Result.Ok -> parsed.value
            is Result.Err -> throw IllegalStateException(parsed.error.message)
        }
    }
}
