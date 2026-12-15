package com.example.stock.core.domain.hedge.model

import kotlinx.datetime.LocalDate

/**
 * 期貨部位（避險功能架構 5.4）。一筆 = 同一次進場的口數。
 *
 * 價格用 Long（×100，102.50 → 10250），金額用 Long（元）。
 * closeDate 為 null 代表未平倉。
 *
 * @param contractMonth 契約月份 yyyyMM，例如 202612
 * @param dividendAdjustment 除息調整（元，≥ 0）：部位跨過除息日時，期交所在除息當天把「配息 × 乘數 × 口數」
 *        從空方權益數扣掉、加給多方（2026-12-15）。期貨價格也同時掉了配息，用價差算的空單損益會多算這筆，
 *        所以空單要扣回、多單要加回，損益才會跟對帳單一致。沒遇到除息就是 0
 */
data class FuturesPosition(
    val id: Long = 0L,
    val contractCode: String,
    val contractMonth: String,
    val side: FuturesSide,
    val lots: Long,
    val openDate: LocalDate,
    val openPriceTimes100: Long,
    val openFeeAndTax: Long = 0L,
    val closeDate: LocalDate? = null,
    val closePriceTimes100: Long? = null,
    val closeFeeAndTax: Long? = null,
    val note: String = "",
    val dividendAdjustment: Long = 0L
) {
    val isOpen: Boolean get() = closeDate == null
}
