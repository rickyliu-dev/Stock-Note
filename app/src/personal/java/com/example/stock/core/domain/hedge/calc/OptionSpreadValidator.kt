package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.HedgeInputException
import com.example.stock.core.domain.hedge.model.OptionSpread
import com.example.stock.core.domain.hedge.model.OptionSpreadType

/**
 * 收租價差的輸入檢查（卡 57）。不合法時丟出 HedgeInputException，訊息直接顯示在對話框。
 */
object OptionSpreadValidator {

    /**
     * 檢查並整理：未平倉時清掉淨已實現損益。
     * @return 可以存檔的價差
     */
    fun validate(spread: OptionSpread): OptionSpread {
        if (spread.sellStrike <= 0L || spread.buyStrike <= 0L) throw HedgeInputException("履約價要大於 0")
        when (spread.type) {
            OptionSpreadType.CALL -> if (spread.buyStrike <= spread.sellStrike) {
                throw HedgeInputException("Bear Call 的買方履約價要比賣方高")
            }
            OptionSpreadType.PUT -> if (spread.buyStrike >= spread.sellStrike) {
                throw HedgeInputException("Bull Put 的買方履約價要比賣方低")
            }
        }
        if (spread.sets <= 0L) throw HedgeInputException("組數要大於 0")
        spread.entry?.let { entry ->
            if (entry.buyPremiumTimes100 <= 0L) throw HedgeInputException("買方點數要大於 0")
            if (entry.netPremiumTimes100 <= 0L) throw HedgeInputException("賣方點數要比買方點數高")
            if (entry.netPremiumTimes100 != spread.premiumTimes100) throw HedgeInputException("收到點數要等於賣方點數減買方點數")
            if (entry.feePerLot < 0L) throw HedgeInputException("每口手續費不能是負數")
        }
        if (spread.premiumTimes100 <= 0L) throw HedgeInputException("收到點數要大於 0")
        val widthTimes100 = (spread.buyStrike - spread.sellStrike).let { if (it < 0) -it else it } * 100L
        if (spread.premiumTimes100 >= widthTimes100) throw HedgeInputException("收到點數要小於價差寬度")

        val expiryDate = spread.expiryDate
        if (expiryDate != null && expiryDate < spread.openDate) throw HedgeInputException("結算日不能早於進場日")

        val takeProfitDate = spread.takeProfitDate
        val takeProfitAmount = spread.takeProfitAmount
        if ((takeProfitDate == null) != (takeProfitAmount == null)) throw HedgeInputException("取利要同時有日期和金額")
        if (takeProfitAmount != null && takeProfitAmount <= 0L) throw HedgeInputException("取利實收要大於 0")
        if (takeProfitDate != null && takeProfitDate < spread.openDate) throw HedgeInputException("取利日不能早於進場日")

        val closeDate = spread.closeDate
        if (closeDate == null) {
            // 未平倉：沒有已實現損益
            return spread.copy(realizedPnl = null)
        }
        if (closeDate < spread.openDate) throw HedgeInputException("出場日不能早於進場日")
        if (spread.realizedPnl == null) throw HedgeInputException("平倉要填淨已實現損益（抄期貨商，已扣手續費稅）")
        return spread
    }
}
