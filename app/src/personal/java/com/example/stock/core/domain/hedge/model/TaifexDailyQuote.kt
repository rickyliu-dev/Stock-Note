package com.example.stock.core.domain.hedge.model

import kotlinx.datetime.LocalDate

/**
 * 期交所「期貨每日交易行情」裡的一筆月契約價格（卡 3-6），已經挑過：只有一般交易時段、只有月契約（不含週契約與價差）。
 *
 * @param quoteCode 期交所的契約代碼（例如 TX、SRF）
 * @param priceTimes100 結算價；沒有結算價時是最後成交價
 * @param isSettlement 價格是不是結算價
 */
data class TaifexDailyQuote(
    val quoteCode: String,
    val contractMonth: String,
    val priceTimes100: Long,
    val isSettlement: Boolean,
    val tradingDate: LocalDate
)
