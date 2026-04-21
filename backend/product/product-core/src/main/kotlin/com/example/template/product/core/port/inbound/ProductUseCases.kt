package com.example.template.product.core.port.inbound

import com.example.template.commons.result.Result
import java.time.Instant

interface CreateProductUseCase {
    suspend fun create(command: CreateProductCommand): Result<ProductView>
}

interface GetProductUseCase {
    suspend fun get(command: GetProductCommand): Result<ProductView>
}

interface ListProductsUseCase {
    suspend fun list(command: ListProductsCommand): Result<List<ProductView>>
}

data class CreateProductCommand(val name: String?, val ownerAccountId: String?)

data class GetProductCommand(val productId: String?)

data class ListProductsCommand(val limit: Int? = null)

data class ProductView(val productId: String, val name: String, val ownerAccountId: String, val createdAt: Instant)
