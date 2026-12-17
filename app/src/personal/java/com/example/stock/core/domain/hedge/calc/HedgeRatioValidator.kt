package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.HedgeInputException

/** 區間下限、目標、區間上限三個比例（bp）的大小關係；規則參數和空單比例預設組共用 */
object HedgeRatioValidator {

    /** @throws HedgeInputException 大小關係不對 */
    fun validate(lowerBandBp: Long, targetBp: Long, upperBandBp: Long) {
        if (lowerBandBp <= 0L) throw HedgeInputException("區間下限要大於 0%")
        if (lowerBandBp >= targetBp) throw HedgeInputException("區間下限要小於目標")
        if (targetBp >= upperBandBp) throw HedgeInputException("目標要小於區間上限")
    }
}
