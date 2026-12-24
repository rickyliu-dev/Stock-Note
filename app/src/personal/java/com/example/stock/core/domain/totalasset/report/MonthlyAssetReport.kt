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
 * @param netFlow 起點之後到終點（含）的出入金合計（元，正數 = 放進來），同整體資產頁「扣掉出入金」的算法
 * @param netChangeExcludingFlows 扣掉出入金的淨值變化：真正賺或賠的部分。借錢、還款造成的負債變化也當成出入金
 *   （2026-12-23），和整體資產頁的淨值模式同一個數字
 * @param includesManual 起點到終點之間有手動補的紀錄（2026-12-23）；碰到手動紀錄的那段不扣出入金，同整體資產頁
 * @param optionRealizedPnl 這個月平倉或結算的收租價差淨已實現損益合計（元）
 * @param optionClosedCount 這個月平倉或結算幾筆
 * @param takeProfitAmount 這個月取利實收合計（元）
 * @param takeProfitCount 這個月取利幾筆
 * @param otherAssetsRemoved 起點之後到終點刪掉的其他資產金額（元，2026-12-24）；只是不再算，不是虧損，下面的變化都加回來
 */
data class MonthlyAssetReport(
    val month: ReportMonth,
    val start: TotalAssetSnapshot,
    val end: TotalAssetSnapshot,
    val startsMidMonth: Boolean,
    val isComplete: Boolean,
    val netFlow: Long,
    val netChangeExcludingFlows: Long,
    val includesManual: Boolean,
    val optionRealizedPnl: Long,
    val optionClosedCount: Int,
    val takeProfitAmount: Long,
    val takeProfitCount: Int,
    val otherAssetsRemoved: Long = 0L
) {
    /** 淨值變化 = 終點淨值 − 起點淨值（刪掉的其他資產加回來） */
    val netChange: Long get() = end.net - start.net + otherAssetsRemoved

    /** 淨值變化 %（相對起點淨值）；起點淨值 ≤ 0 時 null */
    val netChangePercent: Double? get() = percentOf(netChange)

    /** 扣掉出入金的淨值變化 % */
    val netChangeExcludingFlowsPercent: Double? get() = percentOf(netChangeExcludingFlows)

    /** 有出入金或借錢、還款要扣時，才另外顯示扣掉後的數字 */
    val hasFlowAdjustment: Boolean get() = netFlow != 0L || netChangeExcludingFlows != netChange

    /** 資產合計（不扣負債）的變化 */
    val assetChange: Long get() = end.total - start.total + otherAssetsRemoved

    /** 負債變化：負數 = 還掉了 */
    val debtChange: Long get() = (end.debt ?: 0L) - (start.debt ?: 0L)

    val stockChange: Long get() = end.stockValue - start.stockValue
    val cashChange: Long get() = end.cash - start.cash
    val futuresChange: Long get() = end.futuresEquity - start.futuresEquity
    val otherAssetsChange: Long get() = end.otherAssets - start.otherAssets + otherAssetsRemoved

    /** 起點或終點有算其他資產，組成才列出來 */
    val hasOtherAssets: Boolean get() = start.otherAssets != 0L || end.otherAssets != 0L

    /** 手動補的紀錄只有資產合計和負債：起點或終點是手動的，就沒有股票、現金、期貨、其他資產的變化可看 */
    val hasBreakdown: Boolean get() = !start.manual && !end.manual

    /** 起點或終點那天沒有期貨權益數可用（當 0 算） */
    val missingFuturesEquity: Boolean get() = !start.hasFuturesEquity || !end.hasFuturesEquity

    /** 這個月有沒有收租或取利 */
    val hasOptionActivity: Boolean get() = optionClosedCount > 0 || takeProfitCount > 0

    private fun percentOf(change: Long): Double? =
        if (start.net > 0L) change.toDouble() / start.net * 100.0 else null
}
