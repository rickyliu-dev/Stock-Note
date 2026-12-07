package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.ComboContract
import com.example.stock.core.domain.hedge.model.ComboPriceSource
import com.example.stock.core.domain.hedge.model.FuturesContractSpec
import com.example.stock.core.domain.hedge.model.FuturesPositionValuation
import com.example.stock.core.domain.hedge.model.FuturesQuote
import com.example.stock.core.domain.hedge.model.FuturesSide
import java.math.BigDecimal
import kotlinx.datetime.LocalDate

/**
 * 組合建議可以用哪些契約、每口名目多少（雜項 23）。契約 = 契約設定裡全部的契約。
 *
 * 每口名目的價格：
 * 1. 手上有這個契約的部位：月份最遠那筆空單採用的現價（同建議口數的參考契約）；只有多單時用月份最遠那筆多單的現價。
 * 2. 沒有：期交所日行情的近月價格（預估結算日還沒過、最快結算的月份；更新期貨價格時順便存的）。
 * 3. 還是沒有：proxy 現貨報價概估（SRF → 0050）。
 * 都沒有的契約不列入。
 */
object ComboContractSelector {

    /** @param computable 契約設定找得到的未平倉部位估值 */
    fun select(
        computable: List<FuturesPositionValuation>,
        specs: List<FuturesContractSpec>,
        quotes: List<FuturesQuote>,
        proxyPrices: Map<String, BigDecimal>,
        today: LocalDate
    ): List<ComboContract> = specs.filter { it.multiplier > 0L }.mapNotNull { spec ->
        val shorts = computable.filter {
            it.position.contractCode == spec.code && it.position.side == FuturesSide.SHORT
        }
        val heldShortLots = shorts.sumOf { it.position.lots }
        val longs = computable.filter {
            it.position.contractCode == spec.code && it.position.side == FuturesSide.LONG
        }
        val farthestPrice = farthestPrice(shorts) ?: farthestPrice(longs)

        val nearMonth = quotes
            .filter { it.contractCode == spec.code && !ExpiredPositionDetector.isExpiredMonth(it.contractMonth, today) }
            .minByOrNull { it.contractMonth }

        val (perLot, source, month) = when {
            farthestPrice != null -> Triple(
                ShortNotionalCalculator.notional(farthestPrice.second, spec.multiplier, 1L),
                ComboPriceSource.POSITION,
                farthestPrice.first
            )
            nearMonth != null -> Triple(
                ShortNotionalCalculator.notional(nearMonth.priceTimes100, spec.multiplier, 1L),
                ComboPriceSource.NEAR_MONTH,
                nearMonth.contractMonth
            )
            else -> {
                val proxy = spec.proxySymbol?.let { proxyPrices[it] }?.takeIf { it.signum() > 0 }
                    ?: return@mapNotNull null
                Triple(proxy.multiply(BigDecimal(spec.multiplier)), ComboPriceSource.PROXY, null)
            }
        }
        ComboContract(
            contractCode = spec.code,
            notionalPerLot = perLot,
            heldShortLots = heldShortLots,
            marginPerLot = spec.originalMarginPerLot,
            priceSource = source,
            priceMonth = month
        )
    }

    /** 月份最遠那筆的（契約月份, 現價 × 100）；都沒有現價時 null */
    private fun farthestPrice(positions: List<FuturesPositionValuation>): Pair<String, Long>? =
        positions
            .filter { it.price != null }
            .maxWithOrNull(compareBy<FuturesPositionValuation>({ it.position.contractMonth }, { it.position.id }))
            ?.let { it.position.contractMonth to it.price!!.priceTimes100 }
}
