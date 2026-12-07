package com.example.stock.core.data.model

import com.example.stock.core.domain.model.DashboardIds
import com.example.stock.core.domain.model.DashboardSettingItem


/**
 * 個股詳情頁看板的版面：預設項目、設定頁顯示的名稱，以及舊版面的補齊
 */
object DashboardLayout {

    /** 設定頁顯示的名稱 (詳情頁會依累積／庫存模式再換標題) */
    fun titleOf(id: DashboardIds): String = when (id) {
        DashboardIds.AVG_COST -> "平均成本"
        DashboardIds.AVG_BUY -> "平均買價"
        DashboardIds.SHARES -> "持有股數"
        DashboardIds.MARKET_VAL -> "總市值"
        DashboardIds.TOTAL_COST -> "淨投入／庫存成本"
        DashboardIds.DIVIDEND -> "股息收入"
        DashboardIds.DAILY_PROFIT -> "今日損益"
        DashboardIds.UNREALIZED -> "未實現損益"
        DashboardIds.REALIZED -> "已實現損益"
        DashboardIds.CUMULATIVE_PROFIT -> "累積損益"
        DashboardIds.BREAK_EVEN -> "損益兩平價"
        DashboardIds.HOLDING_DAYS -> "持有天數"
    }

    /** 原本就有的九格 (預設開啟) */
    private val defaultVisibleIds = listOf(
        DashboardIds.AVG_COST,
        DashboardIds.AVG_BUY,
        DashboardIds.SHARES,
        DashboardIds.MARKET_VAL,
        DashboardIds.TOTAL_COST,
        DashboardIds.DIVIDEND,
        DashboardIds.DAILY_PROFIT,
        DashboardIds.UNREALIZED,
        DashboardIds.REALIZED
    )

    /** 之後新增的項目 (預設關閉，排在最後)；CUMULATIVE_PROFIT 與上方大卡片重複，不放進看板 */
    private val optionalIds = listOf(
        DashboardIds.BREAK_EVEN,
        DashboardIds.HOLDING_DAYS
    )

    val defaultItems: List<DashboardSettingItem> =
        defaultVisibleIds.map { DashboardSettingItem(it, titleOf(it), isVisible = true) } +
            optionalIds.map { DashboardSettingItem(it, titleOf(it), isVisible = false) }

    /**
     * 把存起來的版面整理成目前版本可用的樣子：
     * - 沒存過 → 預設版面
     * - 保留使用者的順序與開關，名稱改用目前的 [titleOf]
     * - 去掉看板不提供的項目與重複項目
     * - 補上清單裡沒有的項目 (照預設的開關，排在最後)
     */
    fun normalize(saved: List<DashboardSettingItem>?): List<DashboardSettingItem> {
        if (saved == null) return defaultItems

        val allowedIds = defaultItems.map { it.id }.toSet()
        val kept = saved
            .filter { it.id in allowedIds }
            .distinctBy { it.id }
            .map { it.copy(title = titleOf(it.id)) }

        val keptIds = kept.map { it.id }.toSet()
        val missing = defaultItems.filter { it.id !in keptIds }

        return kept + missing
    }
}
