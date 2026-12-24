package com.example.stock.core.domain.totalasset.report

import com.example.stock.core.domain.hedge.model.OptionSpread
import com.example.stock.core.domain.totalasset.OtherAssetRemoval
import com.example.stock.core.domain.totalasset.TotalAssetChartValue
import com.example.stock.core.domain.totalasset.TotalAssetFlow
import com.example.stock.core.domain.totalasset.TotalAssetReturnCalculator
import com.example.stock.core.domain.totalasset.TotalAssetSnapshot
import kotlinx.datetime.LocalDate

/**
 * 從整體資產的每日紀錄算每個月的月報（2026-12-19，純計算）。
 *
 * - 起點：上個月最後一筆；沒有更早的紀錄時用這個月第一筆（那個月只算從那天起的變化）
 * - 終點：這個月最後一筆（不含今天以後）；這個月一筆紀錄都沒有時不出這個月的月報
 * - 出入金：日期在 (起點, 終點] 之間的；直接用整體資產頁淨值模式的 [TotalAssetReturnCalculator.adjust]，
 *   所以借錢、還款也會扣掉，碰到手動紀錄的那段不扣，兩頁的數字一樣
 * - 收租：平倉日（closeDate）在這個月、有填淨已實現損益的價差；取利：取利日在這個月的
 */
object MonthlyAssetReportCalculator {

    /**
     * @param snapshots 真實紀錄＋手動補的紀錄（TotalAssetHistory.merge）；負債要先用 TotalAssetCalculator.fillMissingDebt 補好
     * @param flows TotalAssetReturnCalculator.selectFlows 的結果
     * @param removals 刪掉的其他資產（2026-12-24）；不算虧損
     * @return 新的月份在前
     */
    fun build(
        snapshots: List<TotalAssetSnapshot>,
        flows: List<TotalAssetFlow>,
        spreads: List<OptionSpread>,
        today: LocalDate,
        removals: List<OtherAssetRemoval> = emptyList()
    ): List<MonthlyAssetReport> {
        val points = snapshots.filter { it.date <= today }.sortedBy { it.date }
        if (points.isEmpty()) return emptyList()
        val thisMonth = ReportMonth.of(today)
        return ReportMonth.range(ReportMonth.of(points.first().date), thisMonth).mapNotNull { month ->
            build(month, points, flows, spreads, thisMonth, removals)
        }.reversed()
    }

    private fun build(
        month: ReportMonth,
        points: List<TotalAssetSnapshot>,
        flows: List<TotalAssetFlow>,
        spreads: List<OptionSpread>,
        thisMonth: ReportMonth,
        removals: List<OtherAssetRemoval>
    ): MonthlyAssetReport? {
        val inMonth = points.filter { it.date in month }
        val end = inMonth.lastOrNull() ?: return null
        val before = points.lastOrNull { it.date < month.firstDay }
        val start = before ?: inMonth.first()
        val between = points.filter { it.date >= start.date && it.date <= end.date }
        // 只有一筆紀錄時沒有變化，change 是 null
        val adjusted = TotalAssetReturnCalculator.adjust(between, flows, TotalAssetChartValue.NET, removals).change
        val closed = spreads.filter { spread -> spread.closeDate?.let { it in month } == true && spread.realizedPnl != null }
        val takeProfits = spreads.filter { spread ->
            spread.takeProfitDate?.let { it in month } == true && spread.takeProfitAmount != null
        }
        return MonthlyAssetReport(
            month = month,
            start = start,
            end = end,
            startsMidMonth = before == null,
            isComplete = month < thisMonth,
            netFlow = adjusted?.flows ?: 0L,
            netChangeExcludingFlows = adjusted?.gain ?: 0L,
            includesManual = between.any { it.manual },
            optionRealizedPnl = closed.sumOf { it.realizedPnl ?: 0L },
            optionClosedCount = closed.size,
            takeProfitAmount = takeProfits.sumOf { it.takeProfitAmount ?: 0L },
            takeProfitCount = takeProfits.size,
            otherAssetsRemoved = adjusted?.removed ?: 0L
        )
    }
}
