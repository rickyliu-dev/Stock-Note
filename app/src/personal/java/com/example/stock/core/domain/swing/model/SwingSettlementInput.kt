package com.example.stock.core.domain.swing.model

/**
 * 一季結算的輸入值（卡 41），金額單位新台幣元，比例單位 bp（5000 = 50%）。
 * 代號對應試算表「波段收益分配」的欄位。
 */
data class SwingSettlementInput(
    /** B 季初實質起點：上一季的 L，第一季手動輸入 */
    val startBase: Long,
    /** C 當季新投入資金（入金 − 出金，不含分紅提領；可為負） */
    val newCapital: Long,
    /** E 前季累積欠帳分紅：上一季的 N */
    val carriedDebt: Long,
    /** F 季末帳戶現金 */
    val endCash: Long,
    /** G 季末庫存價值：市值 − 預估賣出手續費與證交稅（2027-01-01 起；更早結算的季存的是還沒扣的市值，不回頭改） */
    val endHoldings: Long,
    /** M 本季實際提領 */
    val withdrawn: Long,
    /** 分紅比例 */
    val profitShareBp: Long,
    /** 現金提領上限 */
    val cashCapBp: Long
)
