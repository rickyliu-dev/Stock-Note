package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.HedgeInputException

/**
 * 避險標的權重的輸入驗證：用小數輸入（0.9、2），存成 weightTimes100（90、200）。
 * 允許 0.01–9.99，最多兩位小數。
 */
object HedgeWeightParser {

    const val MIN_WEIGHT_TIMES_100 = 1L
    const val MAX_WEIGHT_TIMES_100 = 999L

    /** @throws HedgeInputException 輸入不合法，訊息說明原因 */
    fun parse(text: String): Long {
        val times100 = Times100Parser.parse(text)
            ?: throw HedgeInputException("權重要是數字，最多兩位小數（例如 0.9 或 2）")
        return validate(times100)
    }

    /** @throws HedgeInputException 超出 0.01–9.99 */
    fun validate(weightTimes100: Long): Long {
        if (weightTimes100 !in MIN_WEIGHT_TIMES_100..MAX_WEIGHT_TIMES_100) {
            throw HedgeInputException("權重要在 0.01 到 9.99 之間")
        }
        return weightTimes100
    }
}
