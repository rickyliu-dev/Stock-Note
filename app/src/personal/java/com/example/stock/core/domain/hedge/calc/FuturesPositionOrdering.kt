package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.FuturesPositionValuation

/**
 * 期貨部位的排列順序（2026-12-15 Ricky：照合約價值小到大，小型0050、微台、小台、大台）。
 *
 * 一口的合約價值 = 價格 × 乘數：未平倉用現價，已平倉用進場價。
 * 契約設定被刪、算不出價值的排最後。同樣價值的照月份、進場日、id，順序才不會跳。
 */
object FuturesPositionOrdering {

    fun byContractValue(valuations: List<FuturesPositionValuation>): List<FuturesPositionValuation> =
        valuations.sortedWith(
            compareBy<FuturesPositionValuation> { perLotValueTimes100(it) == null }
                .thenBy { perLotValueTimes100(it) ?: 0L }
                .thenBy { it.position.contractCode }
                .thenBy { it.position.contractMonth }
                .thenBy { it.position.openDate }
                .thenBy { it.position.id }
        )

    /** 一口的合約價值（元 ×100）；契約設定找不到時是 null */
    internal fun perLotValueTimes100(valuation: FuturesPositionValuation): Long? {
        val spec = valuation.spec ?: return null
        val price = valuation.price?.priceTimes100 ?: valuation.position.openPriceTimes100
        return price * spec.multiplier
    }
}
