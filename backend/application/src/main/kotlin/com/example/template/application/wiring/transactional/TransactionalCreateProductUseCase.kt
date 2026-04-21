package com.example.template.application.wiring.transactional

import com.example.template.application.db.TransactionRunner
import com.example.template.commons.clock.Clock
import com.example.template.commons.result.Result
import com.example.template.product.core.port.inbound.CreateProductCommand
import com.example.template.product.core.port.inbound.CreateProductUseCase
import com.example.template.product.core.port.inbound.ProductView
import com.example.template.product.core.port.outbound.AccountLookupPort
import com.example.template.product.core.port.outbound.ProductIdGenerator
import com.example.template.product.core.service.CreateProductService
import com.example.template.product.persistence.JooqProductRepository

class TransactionalCreateProductUseCase(
    private val transactionRunner: TransactionRunner,
    private val productIdGenerator: ProductIdGenerator,
    private val accountLookupPort: AccountLookupPort,
    private val clock: Clock,
) : CreateProductUseCase {
    override suspend fun create(command: CreateProductCommand): Result<ProductView> = transactionRunner.run { txDsl ->
        val service = CreateProductService(
            productRepository = JooqProductRepository(txDsl),
            productIdGenerator = productIdGenerator,
            accountLookupPort = accountLookupPort,
            clock = clock,
        )
        service.create(command)
    }
}
