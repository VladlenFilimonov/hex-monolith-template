package com.example.template.product.`in`

import kotlinx.serialization.Serializable

@Serializable
data class CreateProductRequest(val name: String? = null, val ownerAccountId: String? = null)

@Serializable
data class ProductResponse(val productId: String, val name: String, val ownerAccountId: String, val createdAt: String)

@Serializable
data class ProductsResponse(val products: List<ProductResponse>)

@Serializable
data class ErrorResponse(val errorCode: String, val errorMessage: String)
