package com.example.template.commons.result

import com.example.template.commons.error.DomainError

sealed interface Result<out T> {
    data class Ok<T>(val value: T) : Result<T>
    data class Err(val error: DomainError) : Result<Nothing>
}

fun <T> T.ok(): Result<T> = Result.Ok(this)

fun err(error: DomainError): Result<Nothing> = Result.Err(error)

inline fun <T, R> Result<T>.map(transform: (T) -> R): Result<R> = when (this) {
    is Result.Ok -> Result.Ok(transform(value))
    is Result.Err -> this
}

inline fun <T, R> Result<T>.flatMap(transform: (T) -> Result<R>): Result<R> = when (this) {
    is Result.Ok -> transform(value)
    is Result.Err -> this
}

inline fun <T> Result<T>.mapError(transform: (DomainError) -> DomainError): Result<T> = when (this) {
    is Result.Ok -> this
    is Result.Err -> Result.Err(transform(error))
}

fun <T> Result<T>.unwrap(): T = when (this) {
    is Result.Ok -> value
    is Result.Err -> throw DomainErrorException(error)
}

class DomainErrorException(val error: DomainError) : RuntimeException(error.message)
