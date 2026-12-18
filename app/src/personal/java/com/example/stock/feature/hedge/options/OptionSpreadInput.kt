package com.example.stock.feature.hedge.options

import com.example.stock.core.domain.hedge.model.OptionSpread
import com.example.stock.core.domain.hedge.model.OptionSpreadType
import com.example.stock.feature.hedge.common.HedgeInputParser
import kotlinx.datetime.LocalDate

/**
 * 收租價差對話框的輸入（卡 57）。只管「是不是數字」，範圍（Call／Put 履約價方向、收到點數 < 寬度…）由 OptionSpreadValidator 檢查。
 *
 * @param closed 已平倉：出場日與賣方、買方損益才有用
 * @param sellPnlText 賣方那一腳的平倉損益（SC／SP），抄期貨商，可負
 * @param buyPnlText 買方那一腳的平倉損益（BC／BP），抄期貨商，可負；兩格加總存成淨已實現損益
 * @param takeProfitDate 取利在另一個對話框記，這裡原樣帶過去，改價差時不會弄丟
 * @param expiryDate 結算日（v19）
 */
data class OptionSpreadInput(
    val id: Long,
    val openDate: LocalDate,
    val type: OptionSpreadType,
    val sellStrikeText: String,
    val buyStrikeText: String,
    val setsText: String,
    val premiumText: String,
    val closed: Boolean,
    val closeDate: LocalDate,
    val sellPnlText: String,
    val buyPnlText: String,
    val note: String,
    val takeProfitDate: LocalDate? = null,
    val takeProfitAmount: Long? = null,
    val expiryDate: LocalDate? = null
) {
    fun toSpread(): OptionSpread = OptionSpread(
        id = id,
        openDate = openDate,
        type = type,
        sellStrike = HedgeInputParser.wholeNumber(sellStrikeText, "賣方履約價"),
        buyStrike = HedgeInputParser.wholeNumber(buyStrikeText, "買方履約價"),
        sets = HedgeInputParser.wholeNumber(setsText, "組數"),
        premiumTimes100 = HedgeInputParser.priceTimes100(premiumText, "收到點數"),
        closeDate = if (closed) closeDate else null,
        realizedPnl = if (closed) HedgeInputParser.legPnlSum(sellPnlText, buyPnlText) else null,
        takeProfitDate = takeProfitDate,
        takeProfitAmount = takeProfitAmount,
        note = note.trim(),
        expiryDate = expiryDate
    )
}
