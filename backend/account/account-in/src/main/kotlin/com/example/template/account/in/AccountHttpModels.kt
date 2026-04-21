package com.example.template.account.`in`

import kotlinx.serialization.Serializable

@Serializable
data class CreateAccountRequest(val displayName: String? = null)

@Serializable
data class AccountResponse(val accountId: String, val displayName: String, val createdAt: String)

@Serializable
data class AccountsResponse(val accounts: List<AccountResponse>)

@Serializable
data class DeleteAccountCascadeResponse(val accountId: String, val productsArchived: Int)

@Serializable
data class ErrorResponse(val errorCode: String, val errorMessage: String)
