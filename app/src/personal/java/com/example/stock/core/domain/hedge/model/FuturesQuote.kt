package com.example.stock.core.domain.hedge.model

import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate

/**
 * 從期交所日行情自動抓到的期貨價格（卡 3-6），以「契約＋月份」為單位。
 *
 * @param contractCode 本 App 的契約代碼（FuturesContractSpec.code）
 * @param isSettlement true = 一般交易時段的結算價；false = 沒有結算價時用的最後成交價
 * @param tradingDate 行情日期（收盤後的日資料，通常是前一個交易日）
 */
data class FuturesQuote(
    val contractCode: String,
    val contractMonth: String,
    val priceTimes100: Long,
    val isSettlement: Boolean,
    val tradingDate: LocalDate,
    val fetchedAt: Instant
)
