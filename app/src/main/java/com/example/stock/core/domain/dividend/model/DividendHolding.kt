package com.example.stock.core.domain.dividend.model

import java.math.BigDecimal

/**
 * 配息提醒用的現貨持股：所有新台幣帳戶同一檔加總（股）。
 * 代號照核心記的（可能帶 .TW），比對時用 [DividendSymbols.normalize]。
 */
data class DividendHolding(
    val symbol: String,
    val shares: BigDecimal
)
