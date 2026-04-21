package com.example.template.commons.value

import com.example.template.commons.error.ErrorCodes
import com.example.template.commons.error.ValidationError
import com.example.template.commons.result.Result
import com.example.template.commons.result.err
import com.example.template.commons.result.ok

interface EntityId {
    val value: String
}

@JvmInline
value class AccountId private constructor(override val value: String) : EntityId {
    companion object {
        fun of(raw: String?): Result<AccountId> = createEntityId("AccountId", raw) { AccountId(it) }
    }
}

@JvmInline
value class ProductId private constructor(override val value: String) : EntityId {
    companion object {
        fun of(raw: String?): Result<ProductId> = createEntityId("ProductId", raw) { ProductId(it) }
    }
}

fun <T> createEntityId(label: String, raw: String?, factory: (String) -> T): Result<T> {
    val trimmed = raw?.trim().orEmpty()
    return if (trimmed.isEmpty()) {
        err(
            ValidationError(
                "$label must be a non-empty string",
                ErrorCodes.COMMONS_VALIDATION_ENTITY_ID_REQUIRED,
            ),
        )
    } else if (trimmed.length > MAX_ID_LENGTH) {
        err(
            ValidationError(
                "$label must be at most $MAX_ID_LENGTH characters",
                ErrorCodes.COMMONS_VALIDATION_ENTITY_ID_TOO_LONG,
            ),
        )
    } else {
        factory(trimmed).ok()
    }
}

private const val MAX_ID_LENGTH = 128
