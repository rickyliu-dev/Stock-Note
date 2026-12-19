package com.example.stock.core.domain.totalasset.report

import com.example.stock.core.domain.hedge.model.OptionSpread
import com.example.stock.core.domain.totalasset.TotalAssetFlow
import com.example.stock.core.domain.totalasset.TotalAssetSnapshot
import kotlinx.datetime.LocalDate

/**
 * 從整體資產的每日紀錄算每個月的月報（2026-12-19，純計算）。
 *
 * - 起點：上個月最後一筆；沒有更早的紀錄時用這個月第一筆（那個月只算從那天起的變化）
 * - 終點：這個月最後一筆（不含今天以後）；這個月一筆紀錄都沒有時不出這個月的月報
 * - 入出金：日期在 (起點, 終點] 之間的，和整體資產頁「扣掉入出金」相同
 * - 收租：平倉日（closeDate）在這個月、有填淨已實現損益的價差；取利：取利日在這個月的
 */
object MonthlyAssetReportCalculator {

    /**
     * @param snapshots 真實紀錄＋往前推估的點；負債要先用 TotalAssetCalculator.fillMissingDebt 補好
     * @param flows TotalAssetReturnCalculator.selectFlows 的結果
     * @return 新的月份在前
     */
    fun build(
        snapshots: List<TotalAssetSnapshot>,
        flows: List<TotalAssetFlow>,
        spreads: List<OptionSpread>,
        today: LocalDate
    ): List<MonthlyAssetReport> {
        val points = snapshots.filter { it.date <= today }.sortedBy { it.date }
        if (points.isEmpty()) return emptyList()
        val thisMonth = ReportMonth.of(today)
        return ReportMonth.range(ReportMonth.of(points.first().date), thisMonth).mapNotNull { month ->
            build(month, points, flows, spreads, thisMonth)
        }.reversed()
    }

    private fun build(
        month: ReportMonth,
        points: List<TotalAssetSnapshot>,
        flows: List<TotalAssetFlow>,
        spreads: List<OptionSpread>,
        thisMonth: ReportMonth
    ): MonthlyAssetReport? {
        val inMonth = points.filter { it.date in month }
        val end = inMonth.lastOrNull() ?: return null
        val before = points.lastOrNull { it.date < month.firstDay }
        val start = before ?: inMonth.first()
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
            netFlow = flows.filter { it.date > start.date && it.date <= end.date }.sumOf { it.amount },
            optionRealizedPnl = closed.sumOf { it.realizedPnl ?: 0L },
            optionClosedCount = closed.size,
            takeProfitAmount = takeProfits.sumOf { it.takeProfitAmount ?: 0L },
            takeProfitCount = takeProfits.size
        )
    }
}
