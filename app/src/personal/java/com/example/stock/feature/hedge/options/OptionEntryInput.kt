package com.example.stock.feature.hedge.options

import com.example.stock.core.domain.hedge.model.HedgeInputException
import com.example.stock.core.domain.hedge.model.OptionEntry
import com.example.stock.core.domain.hedge.model.OptionExpiryKind
import com.example.stock.feature.hedge.common.HedgeInputParser

/** 兩腳點數、種類、每口手續費的輸入（2026-12-30）；新增收租和組數試算共用。範圍由 OptionSpreadValidator 檢查 */
object OptionEntryInput {

    fun parse(sellText: String, buyText: String, kind: OptionExpiryKind?, feeText: String): OptionEntry = OptionEntry(
        sellPremiumTimes100 = HedgeInputParser.priceTimes100(sellText, "賣方點數"),
        buyPremiumTimes100 = HedgeInputParser.priceTimes100(buyText, "買方點數"),
        kind = kind ?: throw HedgeInputException("請選週三選、週五選或月選"),
        feePerLot = HedgeInputParser.wholeNumber(feeText, "每口手續費")
    )

    /** 對話框預覽用：還沒填好時回 null，不丟例外 */
    fun parseOrNull(sellText: String, buyText: String, kind: OptionExpiryKind?, feeText: String): OptionEntry? =
        try {
            parse(sellText, buyText, kind, feeText)
        } catch (e: HedgeInputException) {
            null
        }
}
