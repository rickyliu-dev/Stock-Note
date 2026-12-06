package com.example.stock.feature.swing.common

import com.example.stock.core.ui.component.toCurrencyString
import java.math.BigDecimal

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
}
