package com.example.stock.core.domain.positionfile

import kotlinx.datetime.LocalDate

/**
 * 部位檔的一列：一檔還有持股的股票
 *
 * @param avgCost 平均成本（含買進手續費），和首頁、詳情頁的平均成本同一個數字
 * @param buyDates 還在手上的買入批次的買進日，由舊到新、不重複
 */
data class PositionFileRow(
    val symbol: String,
    val name: String,
    val shares: Double,
    val avgCost: Double,
    val buyDates: List<LocalDate>
)
