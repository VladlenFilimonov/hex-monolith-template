package com.example.template.product.core.domain.model

import com.example.template.commons.value.AccountId
import com.example.template.commons.value.ProductId
import com.example.template.product.core.domain.value.ProductName
import java.time.Instant

data class Product(val productId: ProductId, val name: ProductName, val ownerAccountId: AccountId, val createdAt: Instant)
