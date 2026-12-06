package com.example.stock.core.domain.swing.repository

import kotlinx.datetime.LocalDate

/** 可替換的日期來源：UseCase 不直接取系統時間，測試才能指定日期（不共用避險的 HedgeClock） */
interface SwingClock {
    fun today(): LocalDate
}
