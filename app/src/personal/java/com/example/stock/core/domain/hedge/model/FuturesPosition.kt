package com.example.stock.core.domain.hedge.model

import kotlinx.datetime.LocalDate

/**
 * 期貨部位（避險功能架構 5.4）。一筆 = 同一次進場的口數。
 *
 * 價格用 Long（×100，102.50 → 10250），金額用 Long（元）。
 * closeDate 為 null 代表未平倉。
 *
 * @param contractMonth 契約月份 yyyyMM，例如 202612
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
    val note: String = ""
) {
    val isOpen: Boolean get() = closeDate == null
}
