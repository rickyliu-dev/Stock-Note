package com.example.stock.feature.hedge.options

import com.example.stock.core.domain.hedge.model.OptionSpreadType
import com.example.stock.core.domain.hedge.model.OptionStrikeSuggestion
import com.example.stock.feature.hedge.common.HedgeFormat
import java.math.BigDecimal

/** 建議 SC／SP 點位底下那一行的白話說明（2026-12-15） */
object StrikeSuggestionText {

    /** 例：指數 27,936.5 × (1 + 1%) = 28,215.87，往上取到 50 點 */
    fun basis(suggestion: OptionStrikeSuggestion, index: BigDecimal, strikeDistanceBp: Long): String {
        val distance = HedgeFormat.bp(strikeDistanceBp)
        val (sign, direction) = when (suggestion.type) {
            OptionSpreadType.CALL -> "+" to "往上"
            OptionSpreadType.PUT -> "−" to "往下"
        }
        return "指數 ${HedgeFormat.spotPrice(index)} × (1 $sign $distance) = ${HedgeFormat.spotPrice(suggestion.targetPrice)}，" +
            "${direction}取到 ${suggestion.strikeInterval} 點"
    }
}
