package com.example.stock.core.data.hedge

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * hedge_rules 表：避險規則參數，固定只有一列（id = 1）。
 * 沒有資料列時 Repository 回傳 HedgeRules 的預設值，第一次修改才寫入。
 *
 * 比例類用 bp（0.01%）存成整數：2500 = 25%。
 */
@Entity(tableName = "hedge_rules")
data class HedgeRulesEntity(
    @PrimaryKey
    val id: Long = SINGLE_ROW_ID,
    @ColumnInfo(defaultValue = "2500")
    val lowerBandBp: Long = 2500L,
    @ColumnInfo(defaultValue = "3500")
    val upperBandBp: Long = 3500L,
    @ColumnInfo(defaultValue = "3000")
    val targetBp: Long = 3000L,
    @ColumnInfo(defaultValue = "1000")
    val rebalanceTriggerBp: Long = 1000L,
    @ColumnInfo(defaultValue = "200")
    val maintenanceFloorPct: Long = 200L,
    @ColumnInfo(defaultValue = "300")
    val maintenanceBasePct: Long = 300L,
    @ColumnInfo(defaultValue = "SRF")
    val defaultContractCode: String = "SRF",
    // v4（輔助 A）：資金試算的參數
    /** 備用金保留水位（bp）：淨空單名目 × 這個比例。v7 起停用（由 reserveMultipleTimes100 取代），欄位保留 */
    @ColumnInfo(defaultValue = "1000")
    val reserveRatioBp: Long = 1000L,
    /** 賣出補資金的上限（bp）：sellSymbol 持股市值 × 這個比例 */
    @ColumnInfo(defaultValue = "2000")
    val sellCapBp: Long = 2000L,
    /** 可以賣出來補加空資金的標的 */
    @ColumnInfo(defaultValue = "00685L")
    val sellSymbol: String = "00685L",
    // v5（輔助 B）：下跌獲利處理試算的參數
    /** 選擇 3（平倉鎖利）開放門檻（bp）：每口名目 ÷ 避險基礎 ≤ 這個比例才開放 */
    @ColumnInfo(defaultValue = "500")
    val optionThreeMaxBp: Long = 500L,
    /** 選擇 2（出金買現貨）預設帶入的買進標的 */
    @ColumnInfo(defaultValue = "0050")
    val defaultBuySymbol: String = "0050",
    // v7（卡 29）：備用金池目標值 T = 原始保證金合計 × 這個倍數 ÷ 100（450 = 4.5 倍）；取代 reserveRatioBp（停用但保留）
    // v12 起停用（由 reserveTargetBp 取代），欄位保留
    @ColumnInfo(defaultValue = "450")
    val reserveMultipleTimes100: Long = 450L,
    // v12（卡 53，資金規則 v1.0）
    /** 備用金池目標值 T = 避險基礎 × 這個比例（bp，3333 = 33.33%） */
    @ColumnInfo(defaultValue = "3333")
    val reserveTargetBp: Long = 3333L,
    /** 維持率達到這個百分比就出金降回基準（卡 54） */
    @ColumnInfo(defaultValue = "400")
    val withdrawTriggerPct: Long = 400L,
    /** 上漲重置時總池未達 T：賣出增加金額的這個比例（bp，卡 55） */
    @ColumnInfo(defaultValue = "5000")
    val resetSellBelowTargetBp: Long = 5000L,
    /** 上漲重置時總池已達 T：賣出增加金額的這個比例（bp，卡 55） */
    @ColumnInfo(defaultValue = "3333")
    val resetSellAtTargetBp: Long = 3333L,
    // v16（說明書 v0.11）
    /** 空單取利出金分給獎勵帳戶的百分比 X（0–100） */
    @ColumnInfo(defaultValue = "10")
    val shortProfitRewardPct: Long = 10L,
    // v24（空單比例預設組，2026-12-17）
    /** 目前選中的 hedge_ratio_preset.id；null 代表沒有選（不建外鍵，選的那組被刪掉時讀成沒有選） */
    val selectedRatioPresetId: Long? = null,
    // v27（出金門檻預設組，2026-12-18）
    /** 目前選中的 hedge_withdraw_preset.id；null 代表沒有選（不建外鍵，選的那組被刪掉時讀成沒有選） */
    val selectedWithdrawPresetId: Long? = null
) {
    companion object {
        const val SINGLE_ROW_ID = 1L
    }
}
