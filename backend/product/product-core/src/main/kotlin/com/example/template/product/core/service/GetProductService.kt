package com.example.template.product.core.service

import com.example.template.commons.error.ErrorCodes
import com.example.template.commons.error.NotFoundError
import com.example.template.commons.result.Result
import com.example.template.commons.result.err
import com.example.template.commons.result.ok
import com.example.template.commons.value.ProductId
import com.example.template.product.core.port.inbound.GetProductCommand
import com.example.template.product.core.port.inbound.GetProductUseCase
import com.example.template.product.core.port.inbound.ProductView
import com.example.template.product.core.port.outbound.ProductRepository
import org.slf4j.LoggerFactory

class GetProductService(private val productRepository: ProductRepository) : GetProductUseCase {
    override suspend fun get(command: GetProductCommand): Result<ProductView> {
        val productId = when (val parsed = ProductId.of(command.productId)) {
            is Result.Ok -> parsed.value
            is Result.Err -> return err(parsed.error)
        }

        val product = productRepository.findById(productId)
        if (product == null) {
            logger.warn("GetProduct failed productId={} reason=not_found", productId.value)
            return err(NotFoundError("Product not found", ErrorCodes.PRODUCT_NOT_FOUND))
        }

        return ProductView(
            productId = product.productId.value,
            name = product.name.value,
            ownerAccountId = product.ownerAccountId.value,
            createdAt = product.createdAt,
        ).ok()
    }

    private companion object {
        private val logger = LoggerFactory.getLogger(GetProductService::class.java)
    }
}
