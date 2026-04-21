package com.example.template.product.core.domain.value

import com.example.template.commons.error.ErrorCodes
import com.example.template.commons.error.ValidationError
import com.example.template.commons.result.Result
import com.example.template.commons.result.err
import com.example.template.commons.result.ok

@JvmInline
value class ProductName private constructor(val value: String) {
    companion object {
        private const val MAX_LENGTH = 200

        fun of(raw: String?): Result<ProductName> {
            val trimmed = raw?.trim().orEmpty()
            if (trimmed.isEmpty()) {
                return err(
                    ValidationError(
                        "Product name must be a non-empty string",
                        ErrorCodes.PRODUCT_VALIDATION_NAME_REQUIRED,
                    ),
                )
            }
            if (trimmed.length > MAX_LENGTH) {
                return err(
                    ValidationError(
                        "Product name must be at most $MAX_LENGTH characters",
                        ErrorCodes.PRODUCT_VALIDATION_NAME_TOO_LONG,
                    ),
                )
            }
            return ProductName(trimmed).ok()
        }
    }
}
