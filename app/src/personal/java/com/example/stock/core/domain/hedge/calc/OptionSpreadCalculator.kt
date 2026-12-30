package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.OptionEntry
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
 * 最大獲利       = 收到點數 × 每點金額 × 組數 − 兩腳手續費 − 兩腳期交稅（OptionOpenCostCalculator）
 * ```
 * 最大虧損不加手續費和稅：建議取利、預留金、還能開幾組都照它算（2026-12-30 維持不動）。
 * 沒有兩腳點數的舊紀錄，最大獲利不扣手續費和稅。
 * 金額四捨五入到元（收到點數可以有小數）。
 */
object OptionSpreadCalculator {

    fun figures(spread: OptionSpread, pointValue: Long): OptionSpreadFigures =
        figures(abs(spread.sellStrike - spread.buyStrike), spread.premiumTimes100, spread.sets, pointValue, spread.entry)

    /** 試算用：還沒存檔的寬度與兩腳 */
    fun figures(widthPoints: Long, entry: OptionEntry, sets: Long, pointValue: Long): OptionSpreadFigures =
        figures(widthPoints, entry.netPremiumTimes100, sets, pointValue, entry)

    /** 只有收到點數時（[entry] 是 null）最大獲利沒扣手續費和稅 */
    fun figures(
        widthPoints: Long,
        premiumTimes100: Long,
        sets: Long,
        pointValue: Long,
        entry: OptionEntry? = null
    ): OptionSpreadFigures {
        val thresholdTimes100 = widthPoints * 100L - premiumTimes100
        return OptionSpreadFigures(
            widthPoints = widthPoints,
            earlyCloseThresholdTimes100 = thresholdTimes100,
            maxLoss = pointsToMoney(thresholdTimes100, pointValue, sets),
            grossProfit = pointsToMoney(premiumTimes100, pointValue, sets),
            openCost = entry?.let { OptionOpenCostCalculator.of(it, sets, pointValue) }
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
