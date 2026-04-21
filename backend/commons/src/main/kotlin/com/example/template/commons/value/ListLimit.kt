package com.example.template.commons.value

import com.example.template.commons.error.ErrorCodes
import com.example.template.commons.error.ValidationError
import com.example.template.commons.result.Result
import com.example.template.commons.result.err
import com.example.template.commons.result.ok

@JvmInline
value class ListLimit private constructor(val value: Int) {
    companion object {
        const val MAX = 500
        const val DEFAULT = 100

        fun of(raw: Int?): Result<ListLimit> {
            val value = raw ?: DEFAULT
            if (value !in 1..MAX) {
                return err(
                    ValidationError(
                        "List limit must be between 1 and $MAX",
                        ErrorCodes.COMMONS_VALIDATION_LIST_LIMIT_OUT_OF_RANGE,
                    ),
                )
            }
            return ListLimit(value).ok()
        }
    }
}
