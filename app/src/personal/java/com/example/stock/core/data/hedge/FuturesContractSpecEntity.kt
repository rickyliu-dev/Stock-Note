package com.example.stock.core.data.hedge

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * futures_contract_spec 表：期貨契約設定，主鍵 code（SRF、TMF、MTX、TX）。
 * v9（卡 31）：存每口手續費與期交稅率，新增部位／平倉時自動帶入（每筆仍可手動改）。
 * v8（卡 30）：原始保證金可從期交所自動更新，記下是否自動更新與公告日期。
 */
@Entity(tableName = "futures_contract_spec")
data class FuturesContractSpecEntity(
    @PrimaryKey
    val code: String,
    val displayName: String,
    /** 契約乘數：每 1 元（或 1 點）價格對應的金額 */
    val multiplier: Long,
    /** 每口原始保證金（元），手動更新；0 代表還沒輸入 */
    val originalMarginPerLot: Long,
    /** 沒有手動現價時，用哪個現貨代號的報價概估；null 代表不概估 */
    val proxySymbol: String?,
    /** v6（卡 3-6）：期交所日行情裡的契約代碼；null 代表不自動抓。從 v5 升級時由 HedgeMigration5To6 補上預設值 */
    val quoteCode: String? = null,
    /** v8（卡 30）：按更新時是否用期交所公告的原始保證金蓋掉 */
    @ColumnInfo(defaultValue = "1")
    val marginAutoUpdate: Boolean = true,
    /** v8（卡 30）：originalMarginPerLot 的期交所公告日期（ISO）；null 代表手動輸入 */
    val marginDate: String? = null,
    /** v9（卡 31）：每口手續費（元，進場、出場各收一次） */
    @ColumnInfo(defaultValue = "0")
    val feePerLot: Long = 0L,
    /** v9（卡 31）：期交稅率，百萬分之幾（十萬分之二 = 20） */
    @ColumnInfo(defaultValue = "20")
    val taxRatePpm: Long = 20L
)
