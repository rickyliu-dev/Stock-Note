package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.HedgeInputException

/** 維持率下限、基準、出金門檻三個百分比的大小關係（卡 53）；規則參數和出金門檻預設組共用 */
object HedgeMaintenanceValidator {

    /** @throws HedgeInputException 大小關係不對 */
    fun validate(floorPct: Long, basePct: Long, withdrawTriggerPct: Long) {
        if (floorPct <= 0L) throw HedgeInputException("維持率下限要大於 0%")
        if (floorPct >= basePct) throw HedgeInputException("維持率下限要小於基準")
        if (withdrawTriggerPct <= basePct) throw HedgeInputException("出金門檻要大於基準")
    }
}
