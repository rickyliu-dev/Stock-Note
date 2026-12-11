package com.example.stock.core.data.hedge

import com.example.stock.core.domain.FinancialCalculator
import com.example.stock.core.domain.hedge.model.SpotTrade
import com.example.stock.core.domain.hedge.model.SpotTradeType
import com.example.stock.core.domain.model.TransactionItem
import com.example.stock.core.domain.model.TransactionType
import java.math.BigDecimal

/**
 * 核心交易 → 避險的 [SpotTrade]（卡 55）。金額照核心 GetStockInventoryUseCase 算現金的公式
 * （使用者 2026-12-11 確認），不讀可手改的 total：
 * 買進 = 成交價 × 股數 ＋ 手續費；賣出 = 成交價 × 股數 − 手續費 − 稅（舊資料稅是 0 時用目前公式補算）；
 * 減資 = total（退款 − 手續費）。現金股息、股票股利、分割、入金、出金、調整回傳 null。
 */
object CoreSpotTradeMapper {

    fun toSpotTrade(trade: TransactionItem, currency: String, financialCalculator: FinancialCalculator): SpotTrade? {
        val (type, amount) = when (trade.type) {
            TransactionType.BUY -> SpotTradeType.BUY to (trade.price * trade.shares + trade.fee)
            TransactionType.SELL -> {
                val subtotal = trade.price * trade.shares
                val tax = if (trade.tax > 0) trade.tax
                else financialCalculator.calculateTax(subtotal, financialCalculator.isTaiwanEtf(trade.symbol))
                SpotTradeType.SELL to (subtotal - trade.fee - tax)
            }
            TransactionType.CAPITAL_REDUCTION -> SpotTradeType.CAPITAL_REDUCTION to trade.total
            else -> return null
        }
        return SpotTrade(
            accountId = trade.accountId,
            symbol = trade.symbol,
            date = trade.date,
            type = type,
            // 核心用 Double；valueOf 走十進位字串
            amount = BigDecimal.valueOf(amount),
            currency = currency
        )
    }
}
