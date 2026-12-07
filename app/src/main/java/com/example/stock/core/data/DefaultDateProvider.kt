package com.example.stock.core.data

import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlinx.datetime.todayIn
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DefaultDateProvider @Inject constructor() : DateProvider {
    override fun today(): LocalDate {
        return Clock.System.todayIn(TimeZone.currentSystemDefault())
    }
    
    override fun fromEpochMillis(millis: Long): LocalDate {
        return Instant.fromEpochMilliseconds(millis)
            .toLocalDateTime(TimeZone.currentSystemDefault())
            .date
    }
}
