package com.example.template.commons.error

private val GENERIC_ERROR_CODES = setOf(
    ErrorCodes.VALIDATION_ERROR,
    ErrorCodes.NOT_FOUND,
    ErrorCodes.CONFLICT,
    ErrorCodes.FORBIDDEN,
)

fun DomainError.toContextErrorCode(context: String): String {
    if (code !in GENERIC_ERROR_CODES) {
        return code
    }
    val contextPart = context.uppercase()
    val typePart = when (this) {
        is ValidationError -> "VALIDATION"
        is NotFoundError -> "NOT_FOUND"
        is ConflictError -> "CONFLICT"
        is ForbiddenError -> "FORBIDDEN"
        is InternalError -> "INTERNAL"
    }
    return "${contextPart}_$typePart"
}
