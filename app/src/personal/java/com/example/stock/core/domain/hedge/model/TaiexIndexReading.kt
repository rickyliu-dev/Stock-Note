package com.example.stock.core.domain.hedge.model

import java.math.BigDecimal
import kotlinx.datetime.Instant

/**
 * 加權指數的一筆讀數（避險頁改版，2026-12-15）：收租價差是複式單，看加權指數離 SC／BC 幾點決定動作。
 *
 * @param value 指數（點）
 * @param fetchedAt 抓到或手動輸入的時間
 * @param manual 手動輸入的（抓不到時用）
 * @param quoteTime 證交所資料的日期時間文字（例如「12/14 13:33」）；手動輸入是 null
 * @param isPreviousClose 還沒有今天的成交指數，暫用昨收
 */
data class TaiexIndexReading(
    val value: BigDecimal,
    val fetchedAt: Instant,
    val manual: Boolean,
    val quoteTime: String? = null,
    val isPreviousClose: Boolean = false
)
