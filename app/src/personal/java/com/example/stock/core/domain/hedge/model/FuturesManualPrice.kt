package com.example.stock.core.domain.hedge.model

import kotlinx.datetime.Instant

/**
 * 手動輸入的期貨現價（避險功能架構 5.3），以「契約＋月份」為單位，同月份的多筆部位共用。
 */
data class FuturesManualPrice(
    val contractCode: String,
    val contractMonth: String,
    val priceTimes100: Long,
    val updatedAt: Instant
)
