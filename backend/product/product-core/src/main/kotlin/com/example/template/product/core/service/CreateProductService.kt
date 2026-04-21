package com.example.template.product.core.service

import com.example.template.commons.clock.Clock
import com.example.template.commons.error.ErrorCodes
import com.example.template.commons.error.ValidationError
import com.example.template.commons.result.Result
import com.example.template.commons.result.err
import com.example.template.commons.result.ok
import com.example.template.commons.value.AccountId
import com.example.template.product.core.domain.model.Product
import com.example.template.product.core.domain.value.ProductName
import com.example.template.product.core.port.inbound.CreateProductCommand
import com.example.template.product.core.port.inbound.CreateProductUseCase
import com.example.template.product.core.port.inbound.ProductView
import com.example.template.product.core.port.outbound.AccountLookupPort
import com.example.template.product.core.port.outbound.ProductIdGenerator
import com.example.template.product.core.port.outbound.ProductRepository
import org.slf4j.LoggerFactory

class CreateProductService(
    private val productRepository: ProductRepository,
    private val productIdGenerator: ProductIdGenerator,
    private val accountLookupPort: AccountLookupPort,
    private val clock: Clock,
) : CreateProductUseCase {
    override suspend fun create(command: CreateProductCommand): Result<ProductView> {
        val name = when (val parsed = ProductName.of(command.name)) {
            is Result.Ok -> parsed.value
            is Result.Err -> return err(parsed.error)
        }
        val ownerAccountId = when (val parsed = AccountId.of(command.ownerAccountId)) {
            is Result.Ok -> parsed.value
            is Result.Err -> return err(parsed.error)
        }

        if (!accountLookupPort.exists(ownerAccountId)) {
            logger.warn("CreateProduct rejected ownerAccountId={} reason=account_not_found", ownerAccountId.value)
            return err(
                ValidationError(
                    "Owner account ${ownerAccountId.value} does not exist",
                    ErrorCodes.PRODUCT_VALIDATION_OWNER_ACCOUNT_NOT_FOUND,
                ),
            )
        }

        val product = Product(
            productId = productIdGenerator.next(),
            name = name,
            ownerAccountId = ownerAccountId,
            createdAt = clock.now(),
        )

        logger.info(
            "CreateProduct productId={} name={} ownerAccountId={}",
            product.productId.value,
            product.name.value,
            product.ownerAccountId.value,
        )
        productRepository.save(product)

        return ProductView(
            productId = product.productId.value,
            name = product.name.value,
            ownerAccountId = product.ownerAccountId.value,
            createdAt = product.createdAt,
        ).ok()
    }

    private companion object {
        private val logger = LoggerFactory.getLogger(CreateProductService::class.java)
    }
}
