package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.OptionSpreadType
import com.example.stock.core.domain.hedge.model.OptionStrikeSuggestion
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * 建議的收租履約價（2026-12-15）。
 *
 * ```
 * Bear Call：SC = 指數 × (1 + 履約價距離幅度)，往上取到履約價間距的整數倍；BC = SC ＋ 寬度
 * Bull Put ：SP = 指數 × (1 − 履約價距離幅度)，往下取到履約價間距的整數倍；BP = SP − 寬度
 * ```
 * Call 往上、Put 往下取整，兩邊都離指數遠一點，不會比 1% 更近。
 * 履約價間距在選擇權設定裡可調（OptionRentConfig.strikeIntervalPoints，預設 50 點，台指選擇權近月）。
 */
object OptionStrikeSuggestionCalculator {

    /** 台指選擇權近月的履約價間距（點）；實際用設定裡的值 */
    const val DEFAULT_STRIKE_INTERVAL: Long = 50L

    /**
     * @param index 加權指數；≤ 0 時無法建議
     * @param strikeDistanceBp 履約價距離幅度：100 bp = 1%
     * @param widthPoints 價差寬度（點）；有給才算買方
     * @return index 或 interval 不合理時 null
     */
    fun suggest(
        type: OptionSpreadType,
        index: BigDecimal,
        strikeDistanceBp: Long,
        widthPoints: Long? = null,
        interval: Long = DEFAULT_STRIKE_INTERVAL
    ): OptionStrikeSuggestion? {
        if (index.signum() <= 0 || interval <= 0L) return null
        val distance = strikeDistanceBp.coerceIn(0L, 10_000L)
        val factorBp = when (type) {
            OptionSpreadType.CALL -> 10_000L + distance
            OptionSpreadType.PUT -> 10_000L - distance
        }
        val target = index.multiply(BigDecimal.valueOf(factorBp)).movePointLeft(4)
        val rounding = when (type) {
            OptionSpreadType.CALL -> RoundingMode.CEILING
            OptionSpreadType.PUT -> RoundingMode.FLOOR
        }
        val steps = target.divide(BigDecimal.valueOf(interval), 0, rounding).longValueExact()
        val sell = steps * interval
        val buy = widthPoints?.takeIf { it > 0L }?.let {
            when (type) {
                OptionSpreadType.CALL -> sell + it
                OptionSpreadType.PUT -> sell - it
            }
        }
        return OptionStrikeSuggestion(
            type = type,
            targetPrice = target,
            sellStrike = sell,
            buyStrike = buy,
            strikeInterval = interval
        )
    }
}
