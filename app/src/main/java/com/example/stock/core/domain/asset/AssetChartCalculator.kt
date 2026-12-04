package com.example.stock.core.domain.asset

/** 資產走勢圖的取點與期間變化（雜項 12）；輸入需依日期由舊到新排序 */
object AssetChartCalculator {

    /** 依模式取出要畫的點：累積損益模式略過沒有投入本金的舊資料 */
    fun visiblePoints(points: List<AssetHistoryPoint>, mode: AssetChartMode): List<AssetHistoryPoint> =
        when (mode) {
            AssetChartMode.TOTAL_ASSETS -> points
            AssetChartMode.CUMULATIVE_PROFIT -> points.filter { it.investedCapital != null }
        }

    /** 要畫的數值，與 [visiblePoints] 一一對應 */
    fun values(points: List<AssetHistoryPoint>, mode: AssetChartMode): List<Double> =
        visiblePoints(points, mode).map { point ->
            when (mode) {
                AssetChartMode.TOTAL_ASSETS -> point.totalAssets
                AssetChartMode.CUMULATIVE_PROFIT -> point.cumulativeProfit!!
            }
        }

    /**
     * 時間加權報酬率（TWR，2026-12-04 使用者決定）：不受入金、出金、匯入影響，看真正的整體績效。
     * 相鄰兩點的報酬＝累積損益的變化 ÷ 前一點的總資產（含現金），再全部連乘：Π(1 + rᵢ) − 1。
     * 前一點總資產 ≤ 0（例如賣光且沒有現金）時那一段沒有基準，略過。
     *
     * @param points 都要有投入本金，依日期由舊到新
     * @return 小數（0.1 代表 10%）；沒有任何一段可以算時為 null
     */
    fun timeWeightedReturn(points: List<AssetHistoryPoint>): Double? {
        var growth = 1.0
        var periods = 0
        points.zipWithNext { previous, current ->
            val base = previous.totalAssets
            val previousProfit = previous.cumulativeProfit
            val currentProfit = current.cumulativeProfit
            if (base > 0 && previousProfit != null && currentProfit != null) {
                growth *= 1 + (currentProfit - previousProfit) / base
                periods++
            }
        }
        return if (periods > 0) growth - 1 else null
    }

    /** 期間變化；可畫的點少於兩個時為 null */
    fun periodChange(points: List<AssetHistoryPoint>, mode: AssetChartMode): AssetPeriodChange? {
        val visible = visiblePoints(points, mode)
        if (visible.size < 2) return null
        val first = visible.first()
        val last = visible.last()
        return when (mode) {
            AssetChartMode.TOTAL_ASSETS -> {
                val change = last.totalAssets - first.totalAssets
                val firstInvested = first.investedCapital
                val lastInvested = last.investedCapital
                val investedChange = if (firstInvested != null && lastInvested != null) {
                    lastInvested - firstInvested
                } else null
                AssetPeriodChange(
                    startDate = first.date,
                    endDate = last.date,
                    change = change,
                    // 總資產含投入的錢，百分比會被本金進出影響，不顯示（2026-12-04 使用者決定）
                    percent = null,
                    investedChange = investedChange,
                    profitChange = investedChange?.let { change - it }
                )
            }
            AssetChartMode.CUMULATIVE_PROFIT -> AssetPeriodChange(
                startDate = first.date,
                endDate = last.date,
                change = last.cumulativeProfit!! - first.cumulativeProfit!!,
                percent = timeWeightedReturn(visible)?.let { it * 100 },
                investedChange = null,
                profitChange = null
            )
        }
    }
}
