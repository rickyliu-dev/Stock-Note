package com.example.stock.core.domain.hedge.repository

import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate

/**
 * 可替換的時間來源：計算與 UseCase 不直接取系統時間，測試才能指定日期。
 */
interface HedgeClock {
    fun today(): LocalDate
    fun now(): Instant
}
