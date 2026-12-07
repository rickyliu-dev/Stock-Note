package com.example.stock.core.data

import kotlinx.datetime.LocalDate

interface DateProvider {
    fun today(): LocalDate
    fun fromEpochMillis(millis: Long): LocalDate
}
