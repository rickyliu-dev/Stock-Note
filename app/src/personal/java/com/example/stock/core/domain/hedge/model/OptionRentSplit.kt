package com.example.stock.core.domain.hedge.model

/**
 * 同一組留存／買回比例的租金合在一起分三份。
 *
 * @param amount 這組比例底下的金額合計（元）
 * @param keep 留存，四捨五入到元
 * @param buyBack 買回現貨，四捨五入到元
 */
data class OptionRentSplit(
    val keepBp: Long,
    val buyBackBp: Long,
    val amount: Long,
    val keep: Long,
    val buyBack: Long
) {
    /** 可花拿剩下的 */
    val spend: Long get() = amount - keep - buyBack
}
