package com.example.stock.core.data.swing

import com.example.stock.core.domain.GetStockInventoryUseCase
import com.example.stock.core.domain.model.StockPosition
import com.example.stock.core.domain.model.TransactionItem
import com.example.stock.core.domain.quote.StockQuote
import com.example.stock.core.domain.repository.SettingsRepository
import com.example.stock.core.domain.stockmove.StockMoveLog
import com.example.stock.core.domain.swing.model.SwingSellCost
import java.math.BigDecimal
import java.math.RoundingMode
import javax.inject.Inject
import kotlinx.datetime.LocalDate

/**
 * 波段帳戶的持股市值與預估賣出成本（2027-01-01）。手續費、折扣、最低手續費、ETF 稅率都用核心首頁預扣的同一套算法
 * （[GetStockInventoryUseCase]），逐檔各算一次；首頁的「預扣」開關只管顯示，季結算一律要扣。
 */
class CoreSwingHoldings @Inject constructor(
    private val inventoryUseCase: GetStockInventoryUseCase
) {

    /** 算好的庫存，賣出成本已經預扣在 netMarketValue */
    fun evaluate(
        transactions: List<TransactionItem>,
        quotes: Map<String, StockQuote>,
        settings: SettingsRepository.TwSettings
    ): GetStockInventoryUseCase.Result = inventoryUseCase(transactions, quotes, settings.copy(showPreDeduct = true))

    fun held(result: GetStockInventoryUseCase.Result): List<StockPosition> =
        result.positions.values.filter { it.shares > 0 }

    /** [evaluate] 結果的預估賣出成本合計 */
    fun sellCost(result: GetStockInventoryUseCase.Result): Long =
        BigDecimal.valueOf(held(result).sumOf { it.marketValue - it.netMarketValue }).setScale(0, RoundingMode.HALF_UP).toLong()

    /**
     * 用某天的收盤價算賣出成本。
     * @param transactions 那天的持股交易，見 [transactionsAsOf]
     * @param closes 交易代號 → 收盤價；沒有的用平均成本估，名稱放進 [SwingSellCost.estimatedStocks]
     */
    fun sellCostAt(
        transactions: List<TransactionItem>,
        closes: Map<String, Double>,
        settings: SettingsRepository.TwSettings
    ): SwingSellCost {
        val quotes = closes.mapValues { (_, price) -> StockQuote(currentPrice = price, change = 0.0, changePercent = 0.0) }
        val result = evaluate(transactions, quotes, settings)
        return SwingSellCost(
            amount = sellCost(result),
            estimatedStocks = held(result).filter { it.symbol !in closes }.map { it.name }
        )
    }

    /**
     * 帳戶在某天結束時的交易。換帳戶的股票帶著原本的買進日期，只看日期會把之後才移進來的也算進去，
     * 所以把那天以後的移動一筆一筆倒回去。
     * @param all 所有帳戶的交易：已經移出去的現在在別的帳戶
     */
    fun transactionsAsOf(
        accountId: Long,
        date: LocalDate,
        all: List<TransactionItem>,
        moves: List<StockMoveLog>
    ): List<TransactionItem> {
        val ids = all.filter { it.accountId == accountId }.map { it.id }.toMutableSet()
        moves.filter { it.date > date }.sortedByDescending { it.id }.forEach { move ->
            if (move.targetAccountId == accountId) ids -= move.transactionIds
            if (move.sourceAccountId == accountId) ids += move.transactionIds
        }
        return all.filter { it.id in ids && it.date <= date }
    }
}
