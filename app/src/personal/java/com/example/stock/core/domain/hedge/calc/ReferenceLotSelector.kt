package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.FuturesContractSpec
import com.example.stock.core.domain.hedge.model.FuturesPositionValuation
import com.example.stock.core.domain.hedge.model.FuturesSide
import com.example.stock.core.domain.hedge.model.HedgeRules
import com.example.stock.core.domain.hedge.model.ReferenceLot
import java.math.BigDecimal

/**
 * 參考契約與每口名目（避險功能架構 6.4；原本是 ObserveHedgeOverviewUseCase 的 private 函式，雜項 20 抽出）。
 *
 * - 有空單：用月份最遠的那筆空單（之後要加減的通常是它）的契約與現價。
 * - 只有多單：不給建議（null）。
 * - 完全沒有部位：用 defaultContractCode 的契約，現價只能靠 proxy 現貨報價，沒有就 null。
 */
object ReferenceLotSelector {

    /** @param computable 契約設定找得到的未平倉部位估值 */
    fun select(
        computable: List<FuturesPositionValuation>,
        specs: List<FuturesContractSpec>,
        quotePrices: Map<String, BigDecimal>,
        rules: HedgeRules
    ): ReferenceLot? {
        val referenceShort = computable
            .filter { it.position.side == FuturesSide.SHORT }
            .maxWithOrNull(
                compareBy<FuturesPositionValuation>({ it.position.contractMonth }, { it.position.id })
            )

        if (referenceShort != null) {
            val spec = referenceShort.spec ?: return null
            val price = referenceShort.price ?: return null
            return ReferenceLot(spec, ShortNotionalCalculator.notional(price.priceTimes100, spec.multiplier, 1L))
        }
        if (computable.isNotEmpty()) return null // 只有多單：不給建議

        val defaultSpec = specs.firstOrNull { it.code == rules.defaultContractCode } ?: return null
        val proxyPrice = defaultSpec.proxySymbol?.let { quotePrices[it] } ?: return null
        if (proxyPrice.signum() <= 0) return null
        return ReferenceLot(defaultSpec, proxyPrice.multiply(BigDecimal(defaultSpec.multiplier)))
    }
}
