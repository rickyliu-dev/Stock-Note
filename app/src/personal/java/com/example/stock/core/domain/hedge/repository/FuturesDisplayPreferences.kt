package com.example.stock.core.domain.hedge.repository

import kotlinx.coroutines.flow.Flow

/** 部位表格的顯示設定（雜項 28；2026-12-16 加上選擇權已平倉）：記住「彙總／明細」的選擇 */
interface FuturesDisplayPreferences {
    /** true = 彙總（同契約月份多空合成一列）；false = 明細（一筆一列）。預設明細 */
    val groupedFlow: Flow<Boolean>

    suspend fun setGrouped(grouped: Boolean)

    /** 選擇權「持有部位」已平倉的彙總／明細（2026-12-16）：true = 照結算月份彙總。預設明細 */
    val optionClosedGroupedFlow: Flow<Boolean>

    suspend fun setOptionClosedGrouped(grouped: Boolean)

    /** 可花／買回紀錄的彙總／明細（2026-12-23）：true = 一頁一年照月份彙總。預設彙總 */
    val optionTransferGroupedFlow: Flow<Boolean>

    suspend fun setOptionTransferGrouped(grouped: Boolean)

    /** 期貨出入金清單的彙總／明細（2026-12-28）：true = 一頁一年照月份彙總。預設明細 */
    val cashTransferGroupedFlow: Flow<Boolean>

    suspend fun setCashTransferGrouped(grouped: Boolean)
}
