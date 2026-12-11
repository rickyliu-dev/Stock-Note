package com.example.stock.feature.hedge.overview

import com.example.stock.core.domain.hedge.model.FuturesDataRefreshResult

/**
 * 週檢視頁報價區的期交所資料訊息（雜項 27；原本是 HedgeOverviewViewModel.futuresErrorText）。
 *
 * - 錯誤（紅字）：日行情、保證金表抓失敗；MIS 與日行情**都**失敗時兩個原因都列。
 * - 提示（灰字）：只有 MIS 即時行情抓不到、日行情沒有失敗（有更新或 1 小時內已抓過）——價格照設計用日行情當備援，
 *   不要看起來像期貨價格全壞（2026-12-11 期交所 MIS 主機回 Cloudflare 520）。
 */
object FuturesRefreshMessages {

    /** @param error 紅字錯誤，多個原因用換行分開；@param notice 灰字提示 */
    data class Messages(val error: String? = null, val notice: String? = null)

    private const val INTRADAY_ERROR_PREFIX = "抓不到期交所即時行情："

    fun of(result: FuturesDataRefreshResult): Messages {
        val margins = result.margins
        val marginNotFound = if (margins.error == null && margins.failed.isNotEmpty()) {
            "期交所保證金表裡找不到：${margins.failed.joinToString("、")}（原始保證金維持原值）"
        } else null
        val dailyFailed = result.futures.error != null
        // MIS 抓到了就不顯示日行情的錯誤（日行情只是備援）
        val dailyError = result.futures.error?.takeIf { result.intraday.updated.isEmpty() }
        // MIS 的錯誤只有在日行情也失敗時才是紅字；日行情沒失敗時改成灰字提示
        val intradayError = result.intraday.error?.takeIf { dailyFailed }
        val notice = result.intraday.error?.takeIf { !dailyFailed }?.let { error ->
            "即時行情暫時抓不到（${error.removePrefix(INTRADAY_ERROR_PREFIX)}），期貨價格先用期交所日行情（收盤價）。"
        }
        val error = listOfNotNull(dailyError, intradayError, margins.error, marginNotFound).joinToString("\n").ifEmpty { null }
        return Messages(error = error, notice = notice)
    }
}
