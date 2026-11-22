package com.example.stock.core.domain.hedge.usecase

import com.example.stock.core.domain.hedge.calc.OptionThreeCalculator
import com.example.stock.core.domain.hedge.model.HedgeInputException
import com.example.stock.core.domain.hedge.model.HedgeOverview
import com.example.stock.core.domain.hedge.model.OptionThreeEligibility
import com.example.stock.core.domain.hedge.model.OptionThreeResult
import javax.inject.Inject

/**
 * 選擇 3（平倉鎖利）試算（輔助 B）。不寫資料庫、不改部位。
 * 以週檢視當下的資料為準（由呼叫端傳入）。
 */
class SimulateOptionThreeUseCase @Inject constructor() {

    /** 目前是否開放選擇 3，以及每口佔避險基礎的比例 */
    fun eligibility(overview: HedgeOverview): OptionThreeEligibility =
        OptionThreeCalculator.eligibility(overview.notionalPerLot, overview.baseValue, overview.rules)

    /** 可以平的空單口數合計 */
    fun closableLots(overview: HedgeOverview): Long = OptionThreeCalculator.closableLots(overview.openValuations)

    /**
     * @throws HedgeInputException 平倉口數不是正數，或超過可平的空單口數
     */
    operator fun invoke(overview: HedgeOverview, closeLots: Long): OptionThreeResult {
        if (closeLots <= 0L) throw HedgeInputException("平倉口數要大於 0")
        val closable = closableLots(overview)
        if (closeLots > closable) throw HedgeInputException("平倉口數不可以超過空單口數（$closable 口）")
        return OptionThreeCalculator.simulate(
            openValuations = overview.openValuations,
            closeLots = closeLots,
            baseValue = overview.baseValue,
            netShortBefore = overview.notional.net,
            rules = overview.rules
        )
    }
}
