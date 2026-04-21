package com.example.template.application.wiring

import com.example.template.application.db.TransactionRunner
import com.example.template.application.wiring.transactional.TransactionalCreateProductUseCase
import com.example.template.commons.clock.Clock
import com.example.template.product.core.port.inbound.CreateProductUseCase
import com.example.template.product.core.port.inbound.GetProductUseCase
import com.example.template.product.core.port.inbound.ListProductsUseCase
import com.example.template.product.core.port.outbound.AccountLookupPort
import com.example.template.product.core.port.outbound.ProductIdGenerator
import com.example.template.product.core.service.GetProductService
import com.example.template.product.core.service.ListProductsService
import com.example.template.product.persistence.JooqProductRepository
import org.jooq.DSLContext

data class ProductWiring(
    val createProductUseCase: CreateProductUseCase,
    val getProductUseCase: GetProductUseCase,
    val listProductsUseCase: ListProductsUseCase,
)

fun buildProductModule(
    dsl: DSLContext,
    transactionRunner: TransactionRunner,
    clock: Clock,
    productIdGenerator: ProductIdGenerator,
    accountLookupPort: AccountLookupPort,
): ProductWiring {
    val productRepository = JooqProductRepository(dsl)
    return ProductWiring(
        createProductUseCase = TransactionalCreateProductUseCase(
            transactionRunner = transactionRunner,
            productIdGenerator = productIdGenerator,
            accountLookupPort = accountLookupPort,
            clock = clock,
        ),
        getProductUseCase = GetProductService(productRepository),
        listProductsUseCase = ListProductsService(productRepository),
    )
}
