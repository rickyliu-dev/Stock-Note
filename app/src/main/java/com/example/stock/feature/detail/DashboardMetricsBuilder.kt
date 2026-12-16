package com.example.stock.feature.detail

import androidx.compose.ui.graphics.Color
import com.example.stock.core.domain.model.DashboardIds
import com.example.stock.core.domain.model.DashboardSettingItem
import com.example.stock.core.domain.model.StockPosition
import com.example.stock.core.ui.component.toCurrencyString
import com.example.stock.core.ui.theme.LossColor
import com.example.stock.core.ui.theme.ProfitColor
import com.example.stock.core.ui.component.item.DashboardMetric
import com.example.stock.feature.detail.component.FormattedValue

/**
 * 把看板版面與持股資料轉成要顯示的格子 (標題、數值文字、顏色)
 * 詳情頁與「自訂儀表板版面」的預覽共用，確保兩邊看到的一樣
 */
object DashboardMetricsBuilder {

    private val profitColoredIds = setOf(DashboardIds.DAILY_PROFIT, DashboardIds.UNREALIZED, DashboardIds.REALIZED)

    fun build(
        layout: List<DashboardSettingItem>,
        position: StockPosition,
        includeDividends: Boolean,
        isCumulative: Boolean,
        holdingDays: Int
    ): List<DashboardMetric> = layout.filter { it.isVisible }.map { item ->
        val result = calculateValue(item.id, position, includeDividends, isCumulative, holdingDays)
        val color = if (item.id in profitColoredIds) {
            when {
                result.rawValue > 0.01 -> ProfitColor
                result.rawValue < -0.01 -> LossColor
                else -> Color.Black
            }
        } else Color.Black

        DashboardMetric(
            id = item.id.key,
            title = titleFor(item, isCumulative),
            value = result.text,
            valueColor = color
        )
    }

    // 動態調整標題以符合當前模式
    private fun titleFor(item: DashboardSettingItem, isCum: Boolean): String = when (item.id) {
        DashboardIds.UNREALIZED -> if (isCum) "總損益" else "未實現損益"
        DashboardIds.TOTAL_COST -> if (isCum) "淨投入" else "庫存成本"
        else -> item.title
    }

    private fun calculateValue(
        id: DashboardIds,
        p: StockPosition,
        includeDiv: Boolean,
        isCum: Boolean,
        holdingDays: Int
    ): FormattedValue {
        when (id) {
            // 價格類：保留兩位小數
            DashboardIds.AVG_COST -> return FormattedValue(p.avgCost.toCurrencyString(2), p.avgCost)
            DashboardIds.AVG_BUY -> return FormattedValue(p.avgBuyPrice.toCurrencyString(2), p.avgBuyPrice)
            DashboardIds.BREAK_EVEN -> {
                // 累積模式＝（買進 − 賣出 − [股息]）÷ 股數；庫存模式就是平均成本
                val v = if (isCum) p.cumulativeBreakEvenPrice(includeDiv) else p.avgCost
                return FormattedValue(v.toCurrencyString(2), v)
            }
            DashboardIds.HOLDING_DAYS -> {
                return FormattedValue("$holdingDays 天", holdingDays.toDouble())
            }
            else -> {}
        }

        val (value, needsPlusSign) = when (id) {
            DashboardIds.SHARES -> p.shares to false
            DashboardIds.MARKET_VAL -> p.marketValue to false
            DashboardIds.TOTAL_COST -> {
                // 累積模式顯示淨投入 (買進 − 賣出，最低 0)；庫存模式顯示當前持股的剩餘成本
                val v = if (isCum) p.netInvestment else p.totalCost
                v to false
            }
            DashboardIds.DIVIDEND -> p.dividendAmount to false
            DashboardIds.DAILY_PROFIT -> p.dailyProfit to true
            DashboardIds.UNREALIZED -> {
                // 這裡的「損益」項目會根據模式切換：
                // 累積模式 = (預估淨市值 + 已實現 + [股息]) - 總投入
                // 庫存模式 = 預估淨市值 - 剩餘持股成本
                val base = p.unrealizedProfit + (if (isCum) p.realizedProfit else 0.0)
                val v = if (includeDiv) base + p.dividendAmount else base
                v to true
            }
            DashboardIds.REALIZED -> {
                // 現金股息也是已實現的收入：開「含息」時算進已實現損益，
                // 與首頁已清倉股票的算法一致，也讓 總損益 = 未實現 + 已實現
                val v = if (includeDiv) p.realizedProfit + p.dividendAmount else p.realizedProfit
                v to true
            }
            else -> 0.0 to false
        }
        val formatted = if (value > 0.01 && needsPlusSign) "+${value.toCurrencyString(0)}" else value.toCurrencyString(0)
        return FormattedValue(formatted, value)
    }
}
