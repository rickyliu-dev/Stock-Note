package com.example.stock.core.domain.hedge.calc

/** 收租買回現貨的金額（卡 57）：和核心新增買進一樣，成交金額 = 成交價 × 股數（無條件捨去到元），總額 = 成交金額 ＋ 手續費 */
object OptionBuyBackCalculator {

    fun subtotal(priceTimes100: Long, shares: Long): Long = Math.multiplyExact(priceTimes100, shares) / 100L

    fun total(priceTimes100: Long, shares: Long, fee: Long): Long = subtotal(priceTimes100, shares) + fee
}
