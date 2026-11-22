package com.example.stock.core.data.hedge

import androidx.room.Entity

/**
 * futures_quote 表（v6，卡 3-6）：從期交所日行情自動抓到的期貨價格，主鍵 (contractCode, contractMonth)，每次覆蓋只存最新一筆。
 * 抓不到的契約月份不寫入，舊的價格保留。
 */
@Entity(
    tableName = "futures_quote",
    primaryKeys = ["contractCode", "contractMonth"]
)
data class FuturesQuoteEntity(
    /** 本 App 的契約代碼（futures_contract_spec.code），不是期交所的代碼 */
    val contractCode: String,
    /** yyyyMM */
    val contractMonth: String,
    /** 價格 ×100 */
    val priceTimes100: Long,
    /** true = 一般交易時段的結算價；false = 沒有結算價時用的最後成交價 */
    val isSettlement: Boolean,
    /** 行情日期（ISO 字串 yyyy-MM-dd） */
    val tradingDate: String,
    /** 抓取時間（epoch 毫秒） */
    val fetchedAt: Long
)
