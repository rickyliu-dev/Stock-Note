package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.OptionSpread
import com.example.stock.core.domain.hedge.model.OptionSpreadFigures
import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.abs

/**
 * 收租價差的公式欄（卡 57，架構 15.2；追蹤表「收租部位紀錄」的 I～L 欄）。
 *
 * ```
 * 價差寬度       = |賣方履約價 − 買方履約價|
 * 提前平倉門檻   = 價差寬度 − 收到點數
 * 最大虧損       = 提前平倉門檻 × 每點金額 × 組數
 * 最大獲利       = 收到點數 × 每點金額 × 組數
 * ```
 * 金額四捨五入到元（收到點數可以有小數）。
 */
object OptionSpreadCalculator {

    fun figures(spread: OptionSpread, pointValue: Long): OptionSpreadFigures =
        figures(abs(spread.sellStrike - spread.buyStrike), spread.premiumTimes100, spread.sets, pointValue)

    /** 試算用：還沒存檔的寬度與收到點數 */
    fun figures(widthPoints: Long, premiumTimes100: Long, sets: Long, pointValue: Long): OptionSpreadFigures {
        val thresholdTimes100 = widthPoints * 100L - premiumTimes100
        return OptionSpreadFigures(
            widthPoints = widthPoints,
            earlyCloseThresholdTimes100 = thresholdTimes100,
            maxLoss = pointsToMoney(thresholdTimes100, pointValue, sets),
            maxProfit = pointsToMoney(premiumTimes100, pointValue, sets)
        )
    }

    private fun pointsToMoney(pointsTimes100: Long, pointValue: Long, sets: Long): Long =
        BigDecimal.valueOf(pointsTimes100)
            .multiply(BigDecimal.valueOf(pointValue))
            .multiply(BigDecimal.valueOf(sets))
            .movePointLeft(2)
            .setScale(0, RoundingMode.HALF_UP)
            .longValueExact()
}
