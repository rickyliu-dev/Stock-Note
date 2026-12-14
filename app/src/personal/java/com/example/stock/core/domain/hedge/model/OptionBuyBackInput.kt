package com.example.stock.core.domain.hedge.model

import kotlinx.datetime.LocalDate

/**
 * 一筆收租買回現貨（卡 57，2026-12-14）：同時寫成核心那個帳戶的現貨買進，不用記兩次。
 *
 * @param priceTimes100 成交價 ×100
 * @param shares 股數，> 0
 * @param fee 手續費（元）；null 時照核心「台股設定」的手續費率、折扣、最低手續費自動算，和核心新增交易一樣
 */
data class OptionBuyBackInput(
    val date: LocalDate,
    val accountId: Long,
    val symbol: String,
    val name: String,
    val priceTimes100: Long,
    val shares: Long,
    val fee: Long?,
    val note: String = ""
)
