package com.example.stock.core.domain

import com.example.stock.core.domain.model.TransactionItem
import com.example.stock.core.domain.quote.TwSymbol
import kotlin.math.floor

/**
 * 一筆交易實際進出帳戶的金額：現金、成本、已實現損益、XIRR 都用這裡的數字。
 *
 * 台股（2026-12-31 使用者定的規則：「台幣的部份都要到個位數，不需要獨立計算，直接抓跟我記錄的金額結果一樣」）：
 * - 直接用紀錄上的總額 [TransactionItem.total]，不再用價格 × 股數另外算一次，才對得上帳。
 *   使用者手動改過總額也照改過的算。
 * - 總額是 0（沒填的舊資料或匯入）才退回重算，算法和新增紀錄時相同：成交金額先去掉小數，再加減手續費和稅。
 * - 金額一律到元，元以下無條件捨去。
 *
 * 美股等其他代號的金額有小數，維持 價格 × 股數 ± 手續費和稅。
 */
object RecordedAmount {

    /** 153.1 × 150 這類乘法在 Double 裡可能變成 22964.999…，差不到這個數字當作剛好整數 */
    private const val ROUNDING_TOLERANCE = 1e-6

    /** 去掉元以下的小數 */
    fun toWholeDollar(amount: Double): Double = floor(amount + ROUNDING_TOLERANCE)

    /** 台股的金額到元，其他代號原樣 */
    fun normalize(symbol: String, amount: Double): Double =
        if (isTwd(symbol)) toWholeDollar(amount) else amount

    /** 成交金額（不含手續費和稅） */
    fun subtotal(symbol: String, price: Double, shares: Int): Double = normalize(symbol, price * shares)

    /** 買進付出去的錢（含手續費） */
    fun paidForBuy(trade: TransactionItem): Double =
        recordedTotal(trade) ?: normalize(trade.symbol, subtotal(trade) + trade.fee)

    /** 賣出拿回來的錢（扣掉手續費和稅） */
    fun receivedFromSell(trade: TransactionItem, financialCalculator: FinancialCalculator): Double {
        recordedTotal(trade)?.let { return it }
        val subtotal = subtotal(trade)
        // 優先使用交易紀錄中儲存的稅金，若為 0 (舊資料) 則依目前公式補算
        val tax = if (trade.tax > 0) trade.tax
        else financialCalculator.calculateTax(subtotal, financialCalculator.isTaiwanEtf(trade.symbol))
        return normalize(trade.symbol, subtotal - trade.fee - tax)
    }

    /** 股息、減資退款拿到的錢：一直都是用紀錄的總額 */
    fun receivedCash(trade: TransactionItem): Double = normalize(trade.symbol, trade.total)

    private fun recordedTotal(trade: TransactionItem): Double? =
        if (isTwd(trade.symbol)) toWholeDollar(trade.total).takeIf { it > 0 } else null

    private fun subtotal(trade: TransactionItem): Double = subtotal(trade.symbol, trade.price, trade.shares)

    private fun isTwd(symbol: String): Boolean = TwSymbol.code(symbol) != null
}
