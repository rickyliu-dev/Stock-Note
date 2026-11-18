package com.example.stock.core.domain.hedge.model

import kotlinx.datetime.LocalDate

/**
 * 維持率紀錄（避險功能架構 5.6）。維持率不存，用 MaintenanceEvaluator 算。
 *
 * @param equity 權益數（元）
 * @param originalMarginTotal 原始保證金合計（元）
 */
data class MarginRecord(
    val id: Long = 0L,
    val date: LocalDate,
    val equity: Long,
    val originalMarginTotal: Long,
    val note: String = ""
)
