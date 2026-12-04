package com.example.stock.core.domain.quote

import java.math.BigDecimal
import kotlinx.datetime.LocalDate

/**
 * 證交所 MIS 的一檔即時報價（上市、上櫃都有）。
 *
 * @param date 報價所屬的交易日；休市時是上一個交易日
 * @param lastPrice 成交價；null 代表沒有成交價，不代表價格是 0。試撮時只會是當天最後一筆真正的成交
 * @param previousClose 昨收
 * @param bestBid 買進第一檔，沒有是 null
 * @param bestAsk 賣出第一檔，沒有是 null
 * @param dataTime 資料時間（MIS 的 tlong，epoch 毫秒），用來分辨晚到的舊回應；沒有是 null
 * @param isTrial 試撮（MIS 的 ts 是 "1"）：買賣價不算數
 * @param lastPriceTime 成交價的時間（HH:mm:ss）；沒有成交價時是報價的時間（MIS 的 t）
 * @param lastPriceSource 成交價的欄位
 */
data class MisQuote(
    val symbol: String,
    val date: LocalDate,
    val lastPrice: BigDecimal?,
    val previousClose: BigDecimal?,
    val bestBid: BigDecimal? = null,
    val bestAsk: BigDecimal? = null,
    val dataTime: Long? = null,
    val isTrial: Boolean = false,
    val lastPriceTime: String? = null,
    val lastPriceSource: LastTradeSource = LastTradeSource.CURRENT
) {
    val lastTrade: LastTrade?
        get() = lastPrice?.let { LastTrade(date, it, dataTime, lastPriceTime, lastPriceSource) }

    /** 買賣第一檔的中間價；只有一邊、買價高於賣價、價差超過 2% 或試撮時是 null */
    val midPrice: BigDecimal?
        get() {
            if (isTrial || bestBid == null || bestAsk == null || bestBid > bestAsk) return null
            val mid = (bestBid + bestAsk).divide(BigDecimal(2))
            return mid.takeIf { bestAsk - bestBid <= it * MAX_SPREAD }
        }

    /** 比 [other] 舊（先比交易日，再比資料時間）。時間不明或相同都不算舊 */
    fun isOlderThan(other: MisQuote): Boolean = isOlderThan(other.date, other.dataTime)

    fun isOlderThan(other: LastTrade): Boolean = isOlderThan(other.date, other.dataTime)

    /** 丟掉價格，只留昨收 */
    fun withoutPrices(): MisQuote = copy(lastPrice = null, bestBid = null, bestAsk = null)

    private fun isOlderThan(otherDate: LocalDate, otherTime: Long?): Boolean = when {
        date != otherDate -> date < otherDate
        dataTime == null || otherTime == null -> false
        else -> dataTime < otherTime
    }

    private companion object {
        /** 樣本裡正常的價差不到 0.6%；剛開盤沒人掛單時可以到 14%，中間價沒有意義 */
        val MAX_SPREAD = BigDecimal("0.02")
    }
}
