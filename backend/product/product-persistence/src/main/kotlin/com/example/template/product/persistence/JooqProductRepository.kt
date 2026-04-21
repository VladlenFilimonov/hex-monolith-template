package com.example.template.product.persistence

import com.example.template.commons.result.Result
import com.example.template.commons.value.AccountId
import com.example.template.commons.value.ProductId
import com.example.template.product.core.domain.model.Product
import com.example.template.product.core.domain.value.ProductName
import com.example.template.product.core.port.outbound.ProductRepository
import org.jooq.DSLContext
import org.slf4j.LoggerFactory
import java.time.ZoneOffset

class JooqProductRepository(private val dsl: DSLContext) : ProductRepository {
    override suspend fun save(product: Product) {
        logger.info("ProductRepository.save productId={}", product.productId.value)
        dbQuery {
            dsl.insertInto(PRODUCTS)
                .set(PRODUCT_ID, product.productId.value)
                .set(PRODUCT_NAME, product.name.value)
                .set(PRODUCT_OWNER_ACCOUNT_ID, product.ownerAccountId.value)
                .set(PRODUCT_CREATED_AT, product.createdAt.atOffset(ZoneOffset.UTC))
                .execute()
        }
    }

    override suspend fun findById(productId: ProductId): Product? {
        logger.info("ProductRepository.findById productId={}", productId.value)
        val record = dbQuery {
            dsl.select(PRODUCT_ID, PRODUCT_NAME, PRODUCT_OWNER_ACCOUNT_ID, PRODUCT_CREATED_AT)
                .from(PRODUCTS)
                .where(PRODUCT_ID.eq(productId.value))
                .fetchOne()
        } ?: return null
        return record.toProduct()
    }

    override suspend fun deleteByOwner(ownerAccountId: AccountId): Int {
        logger.info("ProductRepository.deleteByOwner ownerAccountId={}", ownerAccountId.value)
        return dbQuery {
            dsl.deleteFrom(PRODUCTS)
                .where(PRODUCT_OWNER_ACCOUNT_ID.eq(ownerAccountId.value))
                .execute()
        }
    }

    override suspend fun findRecent(limit: Int): List<Product> {
        if (limit <= 0) {
            return emptyList()
        }
        logger.info("ProductRepository.findRecent limit={}", limit)
        val records = dbQuery {
            dsl.select(PRODUCT_ID, PRODUCT_NAME, PRODUCT_OWNER_ACCOUNT_ID, PRODUCT_CREATED_AT)
                .from(PRODUCTS)
                .orderBy(PRODUCT_CREATED_AT.desc())
                .limit(limit)
                .fetch()
        }
        return records.mapNotNull { it.toProduct() }
    }

    private fun org.jooq.Record.toProduct(): Product? {
        val id = when (val parsed = ProductId.of(get(PRODUCT_ID))) {
            is Result.Ok -> parsed.value
            is Result.Err -> return null
        }
        val name = when (val parsed = ProductName.of(get(PRODUCT_NAME))) {
            is Result.Ok -> parsed.value
            is Result.Err -> return null
        }
        val owner = when (val parsed = AccountId.of(get(PRODUCT_OWNER_ACCOUNT_ID))) {
            is Result.Ok -> parsed.value
            is Result.Err -> return null
        }
        val createdAt = get(PRODUCT_CREATED_AT)?.toInstant() ?: return null
        return Product(productId = id, name = name, ownerAccountId = owner, createdAt = createdAt)
    }

    private companion object {
        private val logger = LoggerFactory.getLogger(JooqProductRepository::class.java)
    }
}
