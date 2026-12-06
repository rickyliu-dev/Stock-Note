package com.example.stock.core.domain.swing.model

import kotlinx.datetime.LocalDate

/**
 * 波段帳戶某一天的現金與持股市值（新台幣元）。
 * @param date 數值的日期：季末用快照時是快照那天（可能早於季末），即時值是今天
 */
data class SwingAccountValues(
    val date: LocalDate,
    val cash: Long,
    val holdings: Long
)
