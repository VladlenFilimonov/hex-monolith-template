package com.example.template.account.core.domain.value

import com.example.template.commons.error.ErrorCodes
import com.example.template.commons.error.ValidationError
import com.example.template.commons.result.Result
import com.example.template.commons.result.err
import com.example.template.commons.result.ok

@JvmInline
value class AccountDisplayName private constructor(val value: String) {
    companion object {
        private const val MAX_LENGTH = 100

        fun of(raw: String?): Result<AccountDisplayName> {
            val trimmed = raw?.trim().orEmpty()
            if (trimmed.isEmpty()) {
                return err(
                    ValidationError(
                        "Account display name must be a non-empty string",
                        ErrorCodes.ACCOUNT_VALIDATION_DISPLAY_NAME_REQUIRED,
                    ),
                )
            }
            if (trimmed.length > MAX_LENGTH) {
                return err(
                    ValidationError(
                        "Account display name must be at most $MAX_LENGTH characters",
                        ErrorCodes.ACCOUNT_VALIDATION_DISPLAY_NAME_TOO_LONG,
                    ),
                )
            }
            return AccountDisplayName(trimmed).ok()
        }
    }
}
