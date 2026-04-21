package com.example.template.product.core.port.outbound

import com.example.template.commons.value.AccountId
import com.example.template.commons.value.ProductId
import com.example.template.product.core.domain.model.Product

interface ProductRepository {
    suspend fun save(product: Product)
    suspend fun findById(productId: ProductId): Product?
    suspend fun findRecent(limit: Int): List<Product>
    suspend fun deleteByOwner(ownerAccountId: AccountId): Int
}

interface ProductIdGenerator {
    fun next(): ProductId
}
