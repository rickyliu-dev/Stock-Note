package com.example.stock.core.domain.hedge.model

import java.math.BigDecimal

/**
 * 一邊（Call 或 Put）的收租風險預算（卡 57，架構 15.3），由 OptionRiskBudgetCalculator 算。
 * Call 靠長方（現貨＋期貨多單）的獲利補，Put 靠避險空單的獲利補（2026-12-14 決定），兩邊分開算。
 *
 * @param type 哪一邊
 * @param notional 撐這邊的名目（元）：Call = 長方名目，Put = 淨空單名目
 * @param budget 風險預算（元）= 名目 × 履約價距離幅度 × 虧損佔比上限，四捨五入到元
 * @param openMaxLoss 這邊未平倉的最大虧損合計（元）
 * @param usage 預算使用率（0.25 = 25%）；預算是 0 時 null
 * @param remaining 剩下的預算（元）= 預算 − 未平倉最大虧損，可能是負數
 */
data class OptionSideBudget(
    val type: OptionSpreadType,
    val notional: Long,
    val budget: Long,
    val openMaxLoss: Long,
    val usage: BigDecimal?,
    val status: OptionBudgetStatus,
    val remaining: Long
)
