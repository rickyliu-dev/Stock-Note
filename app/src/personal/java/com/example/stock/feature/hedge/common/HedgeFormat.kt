package com.example.stock.feature.hedge.common

import com.example.stock.core.domain.hedge.calc.HedgeDisplayRounding
import com.example.stock.core.ui.component.toCurrencyString
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

/**
 * 避險畫面的數字顯示格式。四捨五入只發生在這裡（顯示），判斷用的值不經過這裡。
 */
object HedgeFormat {

    private val symbols = DecimalFormatSymbols(Locale.US)

    /** 金額（元）：1,070,000。沿用核心的 toCurrencyString，和首頁的金額格式一致 */
    fun money(value: Long): String = value.toDouble().toCurrencyString()

    /** 損益：正數加上 + 號 */
    fun signedMoney(value: Long): String = if (value > 0) "+${money(value)}" else money(value)

    /** ×100 的價格：10250 → 102.50 */
    fun price(priceTimes100: Long): String =
        DecimalFormat("#,##0.00", symbols).format(BigDecimal(priceTimes100).movePointLeft(2))

    /** ×100 的價格給輸入欄位當預設文字（沒有千分位、不補 0）：960500 → 9605、9605 → 96.05 */
    fun priceInput(priceTimes100: Long): String =
        BigDecimal(priceTimes100).movePointLeft(2).stripTrailingZeros().toPlainString()

    /** 現貨價格：最多兩位小數 */
    fun spotPrice(price: BigDecimal): String =
        DecimalFormat("#,##0.##", symbols).format(price.setScale(2, RoundingMode.HALF_UP))

    /** 股數：整數股不顯示小數 */
    fun shares(shares: BigDecimal): String = DecimalFormat("#,##0.####", symbols).format(shares)

    /** 比例（0.19158）→ 19.2% */
    fun percent(ratio: BigDecimal, decimals: Int = 1): String =
        "${HedgeDisplayRounding.ratioToPercent(ratio, decimals).toPlainString()}%"

    /** 有正負號的比例（變動幅度）：+6.2%、-3.1% */
    fun signedPercent(ratio: BigDecimal, decimals: Int = 1): String {
        val text = percent(ratio, decimals)
        return if (ratio.signum() > 0) "+$text" else text
    }

    /** bp → 百分比：2500 → 25%、2874 → 28.74% */
    fun bp(bp: Long): String = "${bpNumber(bp)}%"

    /** bp → 百分比數字（不含 % 符號，給輸入欄位當預設文字）：2500 → 25 */
    fun bpNumber(bp: Long): String = BigDecimal(bp).movePointLeft(2).stripTrailingZeros().toPlainString()

    /** 稅率：百萬分之幾 → 百分比文字（20 → 0.002），不含 % 符號（卡 31） */
    fun ppmAsPercent(ppm: Long): String =
        BigDecimal(ppm).movePointLeft(4).stripTrailingZeros().toPlainString()

    /** 權重：90 → 0.9、200 → 2 */
    fun weight(weightTimes100: Long): String =
        BigDecimal(weightTimes100).movePointLeft(2).stripTrailingZeros().toPlainString()

    /** 契約月份：202612 → 2026/12 */
    fun contractMonth(contractMonth: String): String =
        if (contractMonth.length == 6) "${contractMonth.substring(0, 4)}/${contractMonth.substring(4)}" else contractMonth
}
