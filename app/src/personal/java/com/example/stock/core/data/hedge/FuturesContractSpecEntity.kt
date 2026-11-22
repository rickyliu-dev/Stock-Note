package com.example.stock.core.data.hedge

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * futures_contract_spec 表：期貨契約設定，主鍵 code（SRF、TMF、MTX、TX）。
 * 不存手續費率與稅率：手續費與稅在每筆部位手動輸入。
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
    val quoteCode: String? = null
)
