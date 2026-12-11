package com.example.stock.core.domain.hedge.model

import java.math.BigDecimal
import kotlinx.datetime.LocalDate

/**
 * 核心的一筆現貨買賣（卡 55），只帶避險這邊需要的欄位。
 *
 * @param amount 實際從現金出去（買進）或回到現金（賣出、減資）的金額，和核心算現金餘額的公式相同；帳戶幣別
 * @param currency 所屬帳戶的幣別；只有新台幣帳戶算進期間買賣
 */
data class SpotTrade(
    val accountId: Long,
    val symbol: String,
    val date: LocalDate,
    val type: SpotTradeType,
    val amount: BigDecimal,
    val currency: String = SpotHolding.HEDGE_CURRENCY
)
