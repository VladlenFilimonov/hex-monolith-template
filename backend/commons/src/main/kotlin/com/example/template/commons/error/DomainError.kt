package com.example.template.commons.error

sealed interface DomainError {
    val code: String
    val message: String
}

data class ValidationError(override val message: String, override val code: String = ErrorCodes.VALIDATION_ERROR) : DomainError

data class NotFoundError(override val message: String, override val code: String = ErrorCodes.NOT_FOUND) : DomainError

data class ConflictError(override val message: String, override val code: String = ErrorCodes.CONFLICT) : DomainError

data class ForbiddenError(override val message: String, override val code: String = ErrorCodes.FORBIDDEN) : DomainError

data class InternalError(override val message: String, override val code: String = ErrorCodes.APPLICATION_INTERNAL_SERVER_ERROR) : DomainError
