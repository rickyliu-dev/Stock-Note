package com.example.stock.core.domain.swing.model

import kotlinx.datetime.LocalDate

/**
 * 波段帳戶某一天的現金與持股市值（新台幣元）。
 * @param date 數值的日期：季末用快照時是快照那天（可能早於季末），即時值是今天
 * @param holdings 持股市值，還沒扣賣出成本（和首頁的總資產、資產快照相同）
 * @param sellCost 預估賣出手續費與證交稅
 */
data class SwingAccountValues(
    val date: LocalDate,
    val cash: Long,
    val holdings: Long,
    val sellCost: SwingSellCost = SwingSellCost.NONE
) {
    /** 庫存價值 G：市值先扣掉預估賣出成本（2027-01-01） */
    val netHoldings: Long get() = holdings - sellCost.amount
}
