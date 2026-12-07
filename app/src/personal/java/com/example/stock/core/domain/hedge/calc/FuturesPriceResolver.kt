package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.FuturesPriceSource
import com.example.stock.core.domain.hedge.model.FuturesQuote
import com.example.stock.core.domain.hedge.model.ResolvedFuturesPrice
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * 期貨現價的取用順序（避險功能架構 5.3，卡 3-6 起）：手動現價 → 期交所自動抓的價格 → proxy 現貨報價 → 進場價。
 */
object FuturesPriceResolver {

    /**
     * @param manualPriceTimes100 該「契約＋月份」的手動現價（×100），沒有輸入時為 null
     * @param proxyPrice proxySymbol 的現貨報價（例如 0050 的 103.00），沒有報價時為 null
     * @param openPriceTimes100 進場價（×100）
     * @param autoQuote 該「契約＋月份」從期交所自動抓到的價格，沒有時為 null
     */
    fun resolve(
        manualPriceTimes100: Long?,
        proxyPrice: BigDecimal?,
        openPriceTimes100: Long,
        autoQuote: FuturesQuote? = null
    ): ResolvedFuturesPrice {
        if (manualPriceTimes100 != null && manualPriceTimes100 > 0) {
            return ResolvedFuturesPrice(manualPriceTimes100, FuturesPriceSource.MANUAL)
        }
        if (autoQuote != null && autoQuote.priceTimes100 > 0) {
            return ResolvedFuturesPrice(
                priceTimes100 = autoQuote.priceTimes100,
                source = FuturesPriceSource.AUTO,
                quoteDate = autoQuote.tradingDate,
                isSettlement = autoQuote.isSettlement,
                fetchedAt = autoQuote.fetchedAt
            )
        }
        if (proxyPrice != null && proxyPrice.signum() > 0) {
            val times100 = proxyPrice.movePointRight(2).setScale(0, RoundingMode.HALF_UP).toLong()
            return ResolvedFuturesPrice(times100, FuturesPriceSource.PROXY)
        }
        return ResolvedFuturesPrice(openPriceTimes100, FuturesPriceSource.OPEN_PRICE)
    }
}
