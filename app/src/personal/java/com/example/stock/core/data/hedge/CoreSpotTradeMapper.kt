package com.example.stock.core.data.hedge

import com.example.stock.core.domain.FinancialCalculator
import com.example.stock.core.domain.RecordedAmount
import com.example.stock.core.domain.hedge.model.SpotTrade
import com.example.stock.core.domain.hedge.model.SpotTradeType
import com.example.stock.core.domain.model.TransactionItem
import com.example.stock.core.domain.model.TransactionType
import java.math.BigDecimal

/**
 * 核心交易 → 避險的 [SpotTrade]（卡 55）。金額和核心 GetStockInventoryUseCase 算現金時用同一個 [RecordedAmount]：
 * 台股直接用紀錄上的總額（使用者 2026-12-31 決定，取代 12-11 的「不讀可手改的 total」），沒有總額才重算；
 * 減資 = total（退款 − 手續費）。現金股息、股票股利、分割、入金、出金、調整回傳 null。
 */
object CoreSpotTradeMapper {

    fun toSpotTrade(trade: TransactionItem, currency: String, financialCalculator: FinancialCalculator): SpotTrade? {
        val (type, amount) = when (trade.type) {
            TransactionType.BUY -> SpotTradeType.BUY to RecordedAmount.paidForBuy(trade)
            TransactionType.SELL -> SpotTradeType.SELL to RecordedAmount.receivedFromSell(trade, financialCalculator)
            TransactionType.CAPITAL_REDUCTION -> SpotTradeType.CAPITAL_REDUCTION to RecordedAmount.receivedCash(trade)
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
