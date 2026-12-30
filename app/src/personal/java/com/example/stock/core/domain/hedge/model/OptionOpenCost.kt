package com.example.stock.core.domain.hedge.model

/**
 * 一組價差開倉的手續費和期交稅（元，全部組數、兩腳都算），由 OptionOpenCostCalculator 算（2026-12-30）。
 *
 * @param fee 手續費：賣方、買方各收一次
 * @param sellTax 賣方那一腳的期交稅
 * @param buyTax 買方那一腳的期交稅
 */
data class OptionOpenCost(
    val fee: Long,
    val sellTax: Long,
    val buyTax: Long
) {
    val tax: Long get() = sellTax + buyTax
    val total: Long get() = fee + tax
}
