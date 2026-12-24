package com.example.stock.core.domain.hedge.model

import kotlinx.datetime.LocalDate

/**
 * 一次「虧損準備歸零」（hedge.db 的 option_reserve_clear，2026-12-24）：不再留虧損準備時，把帳上剩的餘額清掉。
 * 只清帳面數字，可花欠額、買回欠額、期貨出入金和維持率都不動；刪掉這筆就是還原。
 *
 * @param amount 歸零當時的虧損準備餘額（元，> 0）
 */
data class OptionReserveClear(
    val id: Long = 0L,
    val date: LocalDate,
    val amount: Long
)
