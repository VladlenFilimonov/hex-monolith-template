package com.example.template.application

import com.example.template.commons.result.Result

/**
 * Cross-BC UseCase: creates an account and its initial product atomically.
 * Lives in `application` because it spans two bounded contexts — the TX boundary
 * is where account writes and product writes must commit or roll back together.
 */
interface SignUpWithInitialProductUseCase {
    suspend fun signUp(command: SignUpCommand): Result<SignUpResult>
}

data class SignUpCommand(val displayName: String?, val productName: String?)

data class SignUpResult(val accountId: String, val productId: String)
