package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.FuturesContractSpec
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * 期貨手續費與期交稅的預設值（卡 31）。新增部位、平倉時自動帶入，使用者可以改（公式和期貨商可能差 1 元）。
 * 進場、出場各算一次。純計算，用 BigDecimal，不用 Double。
 */
object FuturesFeeCalculator {

    private val PPM = BigDecimal(1_000_000)

    /** 手續費 = 每口手續費 × 口數 */
    fun fee(lots: Long, spec: FuturesContractSpec): Long = spec.feePerLot * lots

    /** 期交稅 = 價格 × 契約乘數 × 口數 × 稅率（百萬分之幾），全部口數一起算再四捨五入到元 */
    fun tax(priceTimes100: Long, lots: Long, spec: FuturesContractSpec): Long =
        BigDecimal(priceTimes100).movePointLeft(2)
            .multiply(BigDecimal(spec.multiplier))
            .multiply(BigDecimal(lots))
            .multiply(BigDecimal(spec.taxRatePpm))
            .divide(PPM, 0, RoundingMode.HALF_UP)
            .toLong()
}
