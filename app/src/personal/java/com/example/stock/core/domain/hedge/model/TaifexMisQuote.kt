package com.example.stock.core.domain.hedge.model

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime

/**
 * 期交所 MIS 解析出來的一個契約月份價格（雜項 24 第二段）。
 *
 * @param misCode MIS 的商品代號（TXF、MXF、TMF、NYF）
 * @param contractMonth yyyyMM
 * @param isSettlement true = 日盤收盤後公布的當天結算價；false = 盤中或夜盤的成交價
 * @param tradingDate MIS 的 CDate
 * @param quoteTime 價格的時間（台灣時間），用來比較日盤與夜盤哪個比較新；結算價當作當天 13:45
 */
data class TaifexMisQuote(
    val misCode: String,
    val contractMonth: String,
    val priceTimes100: Long,
    val isSettlement: Boolean,
    val tradingDate: LocalDate,
    val quoteTime: LocalDateTime
)
