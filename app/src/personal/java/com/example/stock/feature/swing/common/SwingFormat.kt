package com.example.stock.feature.swing.common

import com.example.stock.core.domain.swing.model.SwingAccountValues
import com.example.stock.core.domain.swing.model.SwingSellCost
import com.example.stock.core.ui.component.toCurrencyString
import java.math.BigDecimal
import kotlinx.datetime.LocalDate

/** 季結算畫面的數字顯示格式（卡 41），金額格式和首頁一致 */
object SwingFormat {

    fun money(value: Long): String = value.toDouble().toCurrencyString()

    /** 正數加上 + 號 */
    fun signedMoney(value: Long): String = if (value > 0) "+${money(value)}" else money(value)

    /** bp → 百分比：279 → 2.79% */
    fun percent(bp: Long): String = "${BigDecimal(bp).movePointLeft(2).stripTrailingZeros().toPlainString()}%"

    /** 報酬率：正數加上 + 號 */
    fun signedPercent(bp: Long): String = if (bp > 0) "+${percent(bp)}" else percent(bp)

    /** ×100 價格：10935 → 109.35 */
    fun price(priceTimes100: Long): String = BigDecimal(priceTimes100).movePointLeft(2).toPlainString()

    /** 庫存價值 G 是怎麼來的：市值扣掉多少（2027-01-01） */
    fun sellCost(values: SwingAccountValues): String =
        "市值 ${money(values.holdings)} − 賣出手續費和證交稅 ${money(values.sellCost.amount)}"

    /** 有股票查不到收盤價、只能估的時候要說明；都查得到時是 null */
    fun estimatedSellCost(sellCost: SwingSellCost, date: LocalDate): String? =
        sellCost.estimatedStocks.takeIf { it.isNotEmpty() }?.let { names ->
            "查不到${names.joinToString("、")}在 $date 的收盤價，賣出手續費和稅先用平均成本估，可能差一點。" +
                "可以晚點重新打開再算一次，或自己改數字。"
        }
}
