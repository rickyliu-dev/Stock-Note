package com.example.stock.feature.hedge.options

import com.example.stock.core.domain.hedge.model.HedgeSymbolRow
import com.example.stock.core.domain.hedge.model.OptionRentOverview
import com.example.stock.core.domain.hedge.model.TaiexIndexReading

/**
 * 選擇權收租頁的狀態（卡 57）；overview 為 null 代表還在讀取。
 *
 * @param buyBackCandidates 記錄買回時可選的標的：新台幣帳戶裡有持股或有勾選計入避險的標的
 * @param accountNames 帳戶 id → 名稱
 * @param index 最新的加權指數（避險頁改版）；沒抓過也沒手動輸入是 null
 * @param indexError 上次抓指數失敗的說明；只提示，不擋其他操作
 * @param isRefreshingIndex 正在抓指數
 */
data class OptionRentUiState(
    val overview: OptionRentOverview? = null,
    val buyBackCandidates: List<HedgeSymbolRow> = emptyList(),
    val accountNames: Map<Long, String> = emptyMap(),
    val index: TaiexIndexReading? = null,
    val indexError: String? = null,
    val isRefreshingIndex: Boolean = false,
    /** 已平倉表格：true = 照結算月份彙總，false = 一組一列（2026-12-16） */
    val closedGrouped: Boolean = false
)
