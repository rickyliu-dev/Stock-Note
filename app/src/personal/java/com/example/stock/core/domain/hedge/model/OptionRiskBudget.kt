package com.example.stock.core.domain.hedge.model

import java.math.BigDecimal

/**
 * 收租的風險預算（卡 57，架構 15.3），由 OptionRiskBudgetCalculator 算。
 *
 * @param longNotional 長方名目（元）= 避險基礎 ＋ 未平倉期貨多單名目
 * @param budget 風險預算（元）= 長方名目 × 履約價距離幅度 × 虧損佔比上限，四捨五入到元
 * @param callOpenMaxLoss Call 未平倉的最大虧損合計（元），對照預算
 * @param putOpenMaxLoss Put 未平倉的最大虧損合計（元），只顯示
 * @param usage 預算使用率（0.25 = 25%）；預算是 0 時 null
 * @param remaining 剩下的預算（元）= 預算 − Call 未平倉最大虧損，可能是負數
 */
data class OptionRiskBudget(
    val longNotional: Long,
    val budget: Long,
    val callOpenMaxLoss: Long,
    val putOpenMaxLoss: Long,
    val usage: BigDecimal?,
    val status: OptionBudgetStatus,
    val remaining: Long
)
