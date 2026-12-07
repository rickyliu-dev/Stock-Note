package com.example.stock.feature.home.component

import com.example.stock.core.domain.asset.AssetChartMode
import com.example.stock.core.domain.asset.AssetHistoryPoint
import com.example.stock.core.ui.component.toCurrencyString

/** 走勢圖點選後的標籤文字（雜項 17） */
object AssetChartSelectionText {

    /** 「2026-12-05　總資產 1,074,991」；累積損益模式顯示「累積損益 +157,752」 */
    fun title(point: AssetHistoryPoint, mode: AssetChartMode, value: Double): String = when (mode) {
        AssetChartMode.TOTAL_ASSETS -> "${point.date}　總資產 ${value.toCurrencyString()}"
        AssetChartMode.CUMULATIVE_PROFIT -> "${point.date}　累積損益 ${signed(value)}"
    }

    /** 總資產模式有投入本金時：「投入 917,239　損益 +157,752」；其他情況 null */
    fun detail(point: AssetHistoryPoint, mode: AssetChartMode): String? {
        if (mode != AssetChartMode.TOTAL_ASSETS) return null
        val invested = point.investedCapital ?: return null
        val profit = point.cumulativeProfit ?: return null
        return "投入 ${invested.toCurrencyString()}　損益 ${signed(profit)}"
    }

    private fun signed(value: Double): String = (if (value >= 0) "+" else "") + value.toCurrencyString()
}
