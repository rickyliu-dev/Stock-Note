package com.example.stock.feature.hedge.options

import com.example.stock.core.domain.hedge.model.OptionEntry
import com.example.stock.core.domain.hedge.model.OptionExpiryKind
import com.example.stock.core.domain.hedge.model.OptionSpread
import com.example.stock.core.domain.hedge.model.OptionSpreadType
import com.example.stock.feature.hedge.common.HedgeInputParser
import kotlinx.datetime.LocalDate

/**
 * 收租價差對話框的輸入（卡 57）。只管「是不是數字」，範圍（Call／Put 履約價方向、收到點數 < 寬度…）由 OptionSpreadValidator 檢查。
 *
 * @param premiumText 收到點數；只有舊紀錄（[entryOptional]）沒補填兩腳時才用，其他一律是賣方 − 買方
 * @param sellPremiumText 賣方那一腳收的點數（2026-12-30）
 * @param buyPremiumText 買方那一腳付的點數
 * @param expiryKind 週三選／週五選／月選；null = 從結算日看不出來，也還沒選
 * @param feeText 每口手續費（元）
 * @param entryOptional v44 以前的紀錄：兩腳都空白就照舊，只存收到點數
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
    val expiryDate: LocalDate? = null,
    val sellPremiumText: String = "",
    val buyPremiumText: String = "",
    val expiryKind: OptionExpiryKind? = null,
    val feeText: String = "",
    val entryOptional: Boolean = false
) {
    /** 舊紀錄沒有補填兩腳：維持只有收到點數，最大獲利不扣手續費和稅 */
    val keepsNetOnly: Boolean get() = entryOptional && sellPremiumText.isBlank() && buyPremiumText.isBlank()

    fun toSpread(): OptionSpread {
        val entry = if (keepsNetOnly) null else OptionEntryInput.parse(sellPremiumText, buyPremiumText, expiryKind, feeText)
        return toSpread(entry)
    }

    private fun toSpread(entry: OptionEntry?) = OptionSpread(
        id = id,
        openDate = openDate,
        type = type,
        sellStrike = HedgeInputParser.wholeNumber(sellStrikeText, "賣方履約價"),
        buyStrike = HedgeInputParser.wholeNumber(buyStrikeText, "買方履約價"),
        sets = HedgeInputParser.wholeNumber(setsText, "組數"),
        premiumTimes100 = entry?.netPremiumTimes100 ?: HedgeInputParser.priceTimes100(premiumText, "收到點數"),
        closeDate = if (closed) closeDate else null,
        realizedPnl = if (closed) HedgeInputParser.legPnlSum(sellPnlText, buyPnlText) else null,
        takeProfitDate = takeProfitDate,
        takeProfitAmount = takeProfitAmount,
        note = note.trim(),
        expiryDate = expiryDate,
        entry = entry
    )
}
