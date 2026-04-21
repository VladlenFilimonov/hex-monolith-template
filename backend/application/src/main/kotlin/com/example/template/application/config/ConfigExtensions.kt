package com.example.template.application.config

import io.ktor.server.config.ApplicationConfig

fun ApplicationConfig.requiredString(path: String): String = property(path).getString().trim().also { value ->
    require(value.isNotEmpty()) { "Config value '$path' must not be blank" }
}

fun ApplicationConfig.requiredInt(path: String): Int = property(path).getString().trim().toInt()

fun ApplicationConfig.optionalString(path: String): String? = propertyOrNull(path)?.getString()?.trim()?.takeIf { it.isNotEmpty() }
