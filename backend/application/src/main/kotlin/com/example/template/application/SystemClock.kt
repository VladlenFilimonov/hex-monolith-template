package com.example.template.application

import com.example.template.commons.clock.Clock
import java.time.Instant

class SystemClock : Clock {
    override fun now(): Instant = Instant.now()
}
