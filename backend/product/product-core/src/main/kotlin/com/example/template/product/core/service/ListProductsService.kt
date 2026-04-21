package com.example.template.product.core.service

import com.example.template.commons.result.Result
import com.example.template.commons.result.err
import com.example.template.commons.result.ok
import com.example.template.commons.value.ListLimit
import com.example.template.product.core.port.inbound.ListProductsCommand
import com.example.template.product.core.port.inbound.ListProductsUseCase
import com.example.template.product.core.port.inbound.ProductView
import com.example.template.product.core.port.outbound.ProductRepository

class ListProductsService(private val productRepository: ProductRepository) : ListProductsUseCase {
    override suspend fun list(command: ListProductsCommand): Result<List<ProductView>> {
        val limit = when (val parsed = ListLimit.of(command.limit)) {
            is Result.Ok -> parsed.value
            is Result.Err -> return err(parsed.error)
        }

        return productRepository.findRecent(limit.value)
            .map { product ->
                ProductView(
                    productId = product.productId.value,
                    name = product.name.value,
                    ownerAccountId = product.ownerAccountId.value,
                    createdAt = product.createdAt,
                )
            }
            .ok()
    }
}
