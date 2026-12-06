package com.example.stock.core.domain.swing.model

/** 一季結算的計算結果（卡 41），代號對應試算表的欄位，金額單位新台幣元 */
data class SwingSettlementResult(
    /** D 當期總成本防線 = B + C */
    val costLine: Long,
    /** H 季末結算基底 = F + G */
    val settlementBase: Long,
    /** I 本季溢出淨利潤 = max(H − D, 0) */
    val excessProfit: Long,
    /** J 理論應分配分紅 = I × 分紅比例 + E（四捨五入） */
    val entitledDividend: Long,
    /** K 本季實際可提領現金 = min(J, floor(F × 現金提領上限)) */
    val withdrawable: Long,
    /** L 季末留存餘額 = H − M（下一季的 B） */
    val retained: Long,
    /** N 剩餘未提領欠帳 = J − M（下一季的 E） */
    val remainingDebt: Long
)
