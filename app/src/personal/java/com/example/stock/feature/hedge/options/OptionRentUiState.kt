package com.example.stock.feature.hedge.options

import com.example.stock.core.domain.hedge.model.HedgeCashAccountRow
import com.example.stock.core.domain.hedge.model.OptionRentOverview
import com.example.stock.core.domain.hedge.model.TaiexIndexReading

/**
 * 選擇權收租頁的狀態（卡 57）；overview 為 null 代表還在讀取。
 *
 * @param cashAccounts 記錄買回時期貨出金可以進的現金帳戶（勾選參與避險的，2026-12-17）
 * @param index 最新的加權指數（避險頁改版）；沒抓過也沒手動輸入是 null
 * @param indexError 上次抓指數失敗的說明；只提示，不擋其他操作
 * @param isRefreshingIndex 正在抓指數
 */
data class OptionRentUiState(
    val overview: OptionRentOverview? = null,
    val cashAccounts: List<HedgeCashAccountRow> = emptyList(),
    val index: TaiexIndexReading? = null,
    val indexError: String? = null,
    val isRefreshingIndex: Boolean = false,
    /** 已平倉表格：true = 照結算月份彙總，false = 一組一列（2026-12-16；2026-12-18 預設彙總） */
    val closedGrouped: Boolean = true,
    /** 可花／買回紀錄表格：true = 一頁一年照月份彙總，false = 一頁一個月、一筆一列（2026-12-23） */
    val transferGrouped: Boolean = true
)
