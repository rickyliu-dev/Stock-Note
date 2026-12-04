package com.example.stock.feature.home

import com.example.stock.core.domain.quote.QuoteOrigin
import com.example.stock.core.domain.quote.QuoteSource
import kotlinx.datetime.LocalDate

/** 首頁價格旁的小字：來源與資料時間。純函式 */
object QuoteLabelFormatter {

    /** @param price 畫面上的價格；沒有價格回傳 null。和來源的價格不同時（例如剛重開、別的頁面更新過）標「前次價格」 */
    fun format(price: Double, origin: QuoteOrigin?, today: LocalDate): String? {
        if (price <= 0.0) return null
        if (origin == null) return KEPT
        if (origin.price != price) return KEPT
        // 不是今天的資料補上日期，避免把昨天的時間看成今天的；收盤一律顯示日期
        val showDate = origin.source == QuoteSource.CLOSE || origin.date != today
        val date = origin.date?.takeIf { showDate }?.let { "%02d/%02d".format(it.monthNumber, it.dayOfMonth) }
        val label = listOfNotNull(name(origin.source), date, origin.time).joinToString(" ")
        return if (origin.isTrial) "試撮・$label" else label
    }

    private fun name(source: QuoteSource): String = when (source) {
        QuoteSource.TRADE -> "成交"
        QuoteSource.LAST_TRADE -> "最後成交"
        QuoteSource.MID -> "買賣中價"
        QuoteSource.PREVIOUS_CLOSE -> "昨收"
        QuoteSource.KEPT -> KEPT
        QuoteSource.CLOSE -> "收盤"
        QuoteSource.FALLBACK -> "Yahoo"
    }

    private const val KEPT = "前次價格"
}
