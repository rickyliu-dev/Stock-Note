package com.example.stock.core.domain.totalasset.report

import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong
import kotlinx.coroutines.flow.Flow

/** 月報通知的設定（2026-12-19），存在 user_settings DataStore */
interface MonthlyReportPreferences {

    /** 每月 1 號以後推上個月的月報；預設開 */
    val enabledFlow: Flow<Boolean>

    suspend fun setEnabled(enabled: Boolean)

    /** 最後一個已經處理過（通知過或確定沒資料）的月份；null = 還沒用過月報 */
    val lastNotifiedMonthFlow: Flow<ReportMonth?>

    suspend fun setLastNotifiedMonth(month: ReportMonth)
}

/** 推月報通知；實作在 core/data/report（Android） */
interface MonthlyReportNotifier {

    /** 有沒有通知權限、通知有沒有被關掉 */
    fun canNotify(): Boolean

    fun notify(report: MonthlyAssetReport)
}

/** 點通知打開月報頁的深層連結（2026-12-19）：通知和 AssetFeatureEntry 共用同一個網址 */
object MonthlyReportLinks {
    const val BASE = "stocknote://asset/monthly-report"
    const val ARG_MONTH = "month"

    /** 給 navDeepLink 的 uriPattern */
    const val URI_PATTERN = "$BASE?$ARG_MONTH={$ARG_MONTH}"

    fun forMonth(month: ReportMonth): String = "$BASE?$ARG_MONTH=$month"
}

/** 月報通知的文字（純計算，測試用得到） */
object MonthlyReportText {

    /** 「11 月資產月報」；這個月還沒過完時「12 月資產月報（到 12/19）」 */
    fun title(report: MonthlyAssetReport): String {
        val base = "${report.month.month} 月資產月報"
        return if (report.isComplete) base else "$base（到 ${report.end.date.monthNumber}/${report.end.date.dayOfMonth}）"
    }

    /** 「淨值 +12,345（+1.2%），扣掉入出金 +8,000。負債 −8,809。收租 +3,000、取利 +20,000」 */
    fun body(report: MonthlyAssetReport): String = buildString {
        append("淨值 ${signed(report.netChange)}")
        report.netChangePercent?.let { append("（${signedPercent(it)}）") }
        if (report.netFlow != 0L) append("，扣掉入出金 ${signed(report.netChangeExcludingFlows)}")
        append("。")
        if (report.debtChange != 0L) append("負債 ${signed(report.debtChange)}。")
        val option = listOfNotNull(
            if (report.optionClosedCount > 0) "收租 ${signed(report.optionRealizedPnl)}" else null,
            if (report.takeProfitCount > 0) "取利 ${signed(report.takeProfitAmount)}" else null
        )
        if (option.isNotEmpty()) append(option.joinToString("、")).append("。")
        if (report.hasEstimated) append("起點含估算。")
    }

    /** 12345 → 「+12,345」、−8809 → 「−8,809」、0 → 「0」 */
    fun signed(value: Long): String = when {
        value > 0L -> "+" + money(value)
        value < 0L -> "−" + money(abs(value))
        else -> "0"
    }

    fun money(value: Long): String = String.format(Locale.US, "%,d", value)

    /** 1.234 → 「+1.2%」 */
    fun signedPercent(percent: Double): String {
        val rounded = (percent * 10).roundToLong() / 10.0
        val text = String.format(Locale.US, "%.1f%%", abs(rounded))
        return when {
            rounded > 0.0 -> "+$text"
            rounded < 0.0 -> "−$text"
            else -> text
        }
    }
}
