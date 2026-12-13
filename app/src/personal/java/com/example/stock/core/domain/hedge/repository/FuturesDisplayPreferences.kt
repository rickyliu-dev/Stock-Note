package com.example.stock.core.domain.hedge.repository

import kotlinx.coroutines.flow.Flow

/** 期貨部位頁的顯示設定（雜項 28）：記住「彙總／明細」的選擇 */
interface FuturesDisplayPreferences {
    /** true = 彙總（同契約月份多空合成一列）；false = 明細（一筆一列）。預設明細 */
    val groupedFlow: Flow<Boolean>

    suspend fun setGrouped(grouped: Boolean)
}
