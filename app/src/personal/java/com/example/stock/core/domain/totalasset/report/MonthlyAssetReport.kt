package com.example.stock.core.domain.totalasset.report

import com.example.stock.core.domain.totalasset.TotalAssetSnapshot

/**
 * 一個月的資產月報（2026-12-19，只有 personal）：整體資產（期貨權益＋現金＋選的帳戶股票現值）、負債、淨值，
 * 和這個月選擇權收租的已實現損益、取利。不存資料庫，每次從整體資產的每日紀錄算出來；舊的月份也看得到。
 *
 * 起點是上個月最後一筆紀錄（沒有的話用這個月第一筆，[startsMidMonth] = true），終點是這個月最後一筆。
 *
 * @param start 起點那天的整體資產；負債已補好
 * @param end 終點那天的整體資產；這個月還沒過完時是今天以前最新的一筆
 * @param isComplete 這個月已經過完（今天在下個月以後）
 * @param netFlow 起點之後到終點（含）的入出金合計（元，正數 = 放進來），同整體資產頁「扣掉入出金」的算法
 * @param optionRealizedPnl 這個月平倉或結算的收租價差淨已實現損益合計（元）
 * @param optionClosedCount 這個月平倉或結算幾筆
 * @param takeProfitAmount 這個月取利實收合計（元）
 * @param takeProfitCount 這個月取利幾筆
 */
data class MonthlyAssetReport(
    val month: ReportMonth,
    val start: TotalAssetSnapshot,
    val end: TotalAssetSnapshot,
    val startsMidMonth: Boolean,
    val isComplete: Boolean,
    val netFlow: Long,
    val optionRealizedPnl: Long,
    val optionClosedCount: Int,
    val takeProfitAmount: Long,
    val takeProfitCount: Int
) {
    /** 淨值變化 = 終點淨值 − 起點淨值 */
    val netChange: Long get() = end.net - start.net

    /** 扣掉入出金的淨值變化：真正賺或賠的部分 */
    val netChangeExcludingFlows: Long get() = netChange - netFlow

    /** 淨值變化 %（相對起點淨值）；起點淨值 ≤ 0 時 null */
    val netChangePercent: Double? get() = percentOf(netChange)

    /** 扣掉入出金的淨值變化 % */
    val netChangeExcludingFlowsPercent: Double? get() = percentOf(netChangeExcludingFlows)

    /** 資產合計（不扣負債）的變化 */
    val assetChange: Long get() = end.total - start.total

    /** 負債變化：負數 = 還掉了 */
    val debtChange: Long get() = (end.debt ?: 0L) - (start.debt ?: 0L)

    val stockChange: Long get() = end.stockValue - start.stockValue
    val cashChange: Long get() = end.cash - start.cash
    val futuresChange: Long get() = end.futuresEquity - start.futuresEquity

    /** 起點或終點是往前推估的點 */
    val hasEstimated: Boolean get() = start.estimated || end.estimated

    /** 起點或終點那天沒有期貨權益數可用（當 0 算） */
    val missingFuturesEquity: Boolean get() = !start.hasFuturesEquity || !end.hasFuturesEquity

    /** 這個月有沒有收租或取利 */
    val hasOptionActivity: Boolean get() = optionClosedCount > 0 || takeProfitCount > 0

    private fun percentOf(change: Long): Double? =
        if (start.net > 0L) change.toDouble() / start.net * 100.0 else null
}
