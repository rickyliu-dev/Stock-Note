package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.FuturesContractSpec
import com.example.stock.core.domain.hedge.model.FuturesManualPrice
import com.example.stock.core.domain.hedge.model.FuturesPosition
import com.example.stock.core.domain.hedge.model.FuturesPositionValuation
import com.example.stock.core.domain.hedge.model.FuturesQuote
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * 把期貨部位配上契約設定與現價，算出每一筆的名目與損益。
 * 期貨部位頁與週檢視頁共用，兩邊看到的數字才會一致。
 */
object FuturesValuationCalculator {

    /**
     * @param quotePrices 現貨報價（代號 → 現價），給 proxySymbol 概估用
     * @param autoQuotes 從期交所自動抓到的期貨價格（卡 3-6）
     */
    fun valuate(
        positions: List<FuturesPosition>,
        specs: List<FuturesContractSpec>,
        manualPrices: List<FuturesManualPrice>,
        quotePrices: Map<String, BigDecimal>,
        autoQuotes: List<FuturesQuote> = emptyList()
    ): List<FuturesPositionValuation> {
        val specByCode = specs.associateBy { it.code }
        val manualByKey = manualPrices.associateBy { it.contractCode to it.contractMonth }
        val autoByKey = autoQuotes.associateBy { it.contractCode to it.contractMonth }

        return positions.map { position ->
            val spec = specByCode[position.contractCode]
            when {
                // 契約設定找不到：不能默默用錯的乘數算，整筆標示無法計算
                spec == null -> FuturesPositionValuation(position, null, null, null, null)

                position.isOpen -> {
                    val price = FuturesPriceResolver.resolve(
                        manualPriceTimes100 = manualByKey[position.contractCode to position.contractMonth]?.priceTimes100,
                        proxyPrice = spec.proxySymbol?.let { quotePrices[it] },
                        openPriceTimes100 = position.openPriceTimes100,
                        autoQuote = autoByKey[position.contractCode to position.contractMonth]
                    )
                    val notional = ShortNotionalCalculator
                        .notional(price.priceTimes100, spec.multiplier, position.lots)
                        .setScale(0, RoundingMode.HALF_UP)
                        .toLong()
                    FuturesPositionValuation(
                        position = position,
                        spec = spec,
                        price = price,
                        notional = notional,
                        profit = FuturesPnlCalculator.unrealized(position, price.priceTimes100, spec.multiplier)
                    )
                }

                else -> FuturesPositionValuation(
                    position = position,
                    spec = spec,
                    price = null,
                    notional = null,
                    profit = FuturesPnlCalculator.realized(position, spec.multiplier)
                )
            }
        }
    }
}
