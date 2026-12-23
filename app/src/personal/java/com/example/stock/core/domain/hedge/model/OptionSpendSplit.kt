package com.example.stock.core.domain.hedge.model

/**
 * 同一個可花比例的錢合在一起分（取利可用、退回的預留金各自一份清單）。
 * 先加總再乘比例，只用過一個比例時和整筆一起算的結果一樣，不會多出四捨五入的誤差。
 *
 * @param spendBp 可花比例
 * @param amount 這個比例底下的金額合計（元）
 * @param spend 可花，四捨五入到元
 */
data class OptionSpendSplit(
    val spendBp: Long,
    val amount: Long,
    val spend: Long
) {
    /** 買回現貨拿剩下的 */
    val buyBack: Long get() = amount - spend
}
