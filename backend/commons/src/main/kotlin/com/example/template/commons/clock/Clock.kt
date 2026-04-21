package com.example.template.commons.clock

import java.time.Instant

interface Clock {
    fun now(): Instant
}
