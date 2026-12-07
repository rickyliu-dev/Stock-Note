package com.example.stock.core.data

import kotlinx.datetime.LocalDate

object DateFormatter {
    fun formatToTwoDigits(value: Int): String {
        return value.toString().padStart(2, '0')
    }
    
    fun parseDate(year: String, month: String, day: String): LocalDate? {
        return try {
            LocalDate(year.toInt(), month.toInt(), day.toInt())
        } catch (e: Exception) {
            null
        }
    }
}
