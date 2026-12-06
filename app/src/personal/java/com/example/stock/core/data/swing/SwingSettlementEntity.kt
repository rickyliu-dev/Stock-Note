package com.example.stock.core.data.swing

import androidx.room.Entity

/**
 * swing_settlement 表（HedgeDatabase v11，卡 41）：每一季的結算紀錄（凍結值），主鍵 (year, quarter)。
 *
 * 只存輸入值（B、C、E、F、G、M 與當時的兩個比例），D、H、I、J、K、L、N 由純計算算出。
 * 比例也一起存，之後在設定頁改比例不會讓舊季度的結果改變。
 * 金額單位是新台幣元；0050 價格存 ×100 的整數（109.35 → 10935），沒有資料時為 null。
 */
@Entity(tableName = "swing_settlement", primaryKeys = ["year", "quarter"])
data class SwingSettlementEntity(
    val year: Int,
    /** 1～4 */
    val quarter: Int,
    /** B 季初實質起點 */
    val startBase: Long,
    /** C 當季新投入資金（可為負） */
    val newCapital: Long,
    /** E 前季累積欠帳分紅 */
    val carriedDebt: Long,
    /** F 季末帳戶現金 */
    val endCash: Long,
    /** G 季末庫存價值 */
    val endHoldings: Long,
    /** M 本季實際提領 */
    val withdrawn: Long,
    val profitShareBp: Long,
    val cashCapBp: Long,
    val benchmarkStartPriceTimes100: Long?,
    val benchmarkEndPriceTimes100: Long?,
    /** 按下結算的日期，ISO（yyyy-MM-dd） */
    val settledDate: String
)
