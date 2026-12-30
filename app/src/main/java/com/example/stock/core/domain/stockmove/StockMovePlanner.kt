package com.example.stock.core.domain.stockmove

import com.example.stock.core.domain.GetStockInventoryUseCase
import com.example.stock.core.domain.model.Account
import com.example.stock.core.domain.model.CostBasisMethod
import com.example.stock.core.domain.model.TransactionItem
import com.example.stock.core.domain.model.TransactionType
import com.example.stock.core.domain.quote.StockQuote
import javax.inject.Inject
import kotlin.math.abs
import kotlin.math.round
import kotlinx.datetime.LocalDate

/**
 * 股票換帳戶時怎麼讓兩邊的現金維持原樣（2026-12-30，使用者回報移動後兩邊現金都變了）。
 *
 * 現金是從買賣紀錄推算的，紀錄搬走，現金就跟著變。這裡在原本的交易日各補一筆入金或出金：
 * 例如搬走一筆 10,000 的買進，來源那天補出金 10,000、目標那天補入金 10,000。
 * 補在原本的日子而不是今天，兩個帳戶「每一天」的現金才都和移動前一樣，之後重算走勢圖也不會多出或少掉一筆錢；
 * 在「調整」之前的也一樣，今天的餘額不會被算兩次。
 *
 * 要補多少不是照交易金額抄，而是用核心算現金的同一套算法比較移動前後每天的現金，
 * 所以只移一部分（例如只移買進、賣出留著）時也對。沒開現金管理的帳戶不補。
 */
class StockMovePlanner @Inject constructor(
    private val inventoryUseCase: GetStockInventoryUseCase
) {

    /**
     * @param sourceTransactions、targetTransactions 兩個帳戶移動前的全部交易
     * @param movingIds 要移的交易，都要在 [sourceTransactions] 裡
     */
    fun plan(
        date: LocalDate,
        source: Account,
        sourceTransactions: List<TransactionItem>,
        target: Account,
        targetTransactions: List<TransactionItem>,
        movingIds: Set<Long>,
        quotes: Map<String, StockQuote>,
        method: CostBasisMethod
    ): StockMovePlan {
        val moved = sourceTransactions.filter { it.id in movingIds }.map { it.copy(accountId = target.id) }
        val (movedCash, movedTrades) = moved.partition { it.type in CASH_TYPES }
        val sourceAfter = AccountView(source, sourceTransactions.filter { it.id !in movingIds })
        // 使用者自己選的現金紀錄照樣搬過去，之後的比較都從搬好現金紀錄的樣子算起
        val targetBefore = AccountView(target, targetTransactions + movedCash)

        val stocks = movedTrades.groupBy { it.symbol }.map { (symbol, trades) ->
            val name = trades.maxBy { it.date }.name
            StockMoveItem(
                symbol = symbol,
                name = name,
                transactionIds = trades.map { it.id },
                valueOut = marketValue(symbol, sourceAfter.trades(symbol) + trades, quotes, method) -
                    marketValue(symbol, sourceAfter.trades(symbol), quotes, method),
                valueIn = marketValue(symbol, targetBefore.trades(symbol) + trades, quotes, method) -
                    marketValue(symbol, targetBefore.trades(symbol), quotes, method),
                sourceCash = keepCash(
                    account = sourceAfter,
                    symbol = symbol,
                    before = sourceAfter.trades(symbol) + trades,
                    after = sourceAfter.trades(symbol),
                    note = StockMoveNote.movedOut(symbol, name, target.name),
                    method = method
                ),
                targetCash = keepCash(
                    account = targetBefore,
                    symbol = symbol,
                    before = targetBefore.trades(symbol),
                    after = targetBefore.trades(symbol) + trades,
                    note = StockMoveNote.movedIn(symbol, name, source.name),
                    method = method
                )
            )
        }
        return StockMovePlan(date, source, target, moved, stocks, movedCash.size)
    }

    /**
     * 一檔股票的交易從 [before] 變成 [after] 時，這個帳戶哪幾天要補多少，才能讓每天結束時的現金都不變。
     * 各檔股票的現金流互相獨立，只有「調整」會把前面的一起蓋掉，所以只要帶這一檔和「調整」一起算。
     */
    private fun keepCash(
        account: AccountView,
        symbol: String,
        before: List<TransactionItem>,
        after: List<TransactionItem>,
        note: String,
        method: CostBasisMethod
    ): StockMoveCashChange {
        if (!account.account.isCashManagementEnabled) return StockMoveCashChange()
        val needed = mutableListOf<TransactionItem>()
        for (date in (before + after).map { it.date }.distinct().sorted()) {
            val expected = cashAtEndOf(date, before + account.adjustments, method)
            val actual = cashAtEndOf(date, after + account.adjustments + needed, method)
            val difference = toCents(expected - actual)
            if (abs(difference) >= MIN_AMOUNT) {
                // 新增的 id 一定比現有的大，同一天的「調整」也排在它前面；這裡用很大的 id 模擬
                needed += cashItem(TEMP_ID + needed.size, account.account.id, date, difference, note)
            }
        }
        return offsetEarlierMoves(needed, account, symbol)
    }

    /** 之前移動這一檔時在同一天補過相反的，就先抵掉，不要一來一回留下兩排互相抵銷的紀錄 */
    private fun offsetEarlierMoves(needed: List<TransactionItem>, account: AccountView, symbol: String): StockMoveCashChange {
        val earlier = account.transactions.filter { it.type in TRANSFER_TYPES && StockMoveNote.isFor(it.note, symbol) }
        val added = mutableListOf<TransactionItem>()
        val updated = mutableListOf<TransactionItem>()
        val deletedIds = mutableListOf<Long>()
        for (item in needed) {
            var rest = signedAmount(item)
            for (entry in earlier) {
                if (abs(rest) < MIN_AMOUNT) break
                val amount = signedAmount(entry)
                // 同一天後面還有「調整」的那筆已經被蓋掉，抵了也不會改到現金
                val isOverridden = account.adjustments.any { it.date == entry.date && it.id > entry.id }
                if (entry.date != item.date || amount * rest >= 0 || isOverridden) continue
                val left = toCents(amount + rest)
                if (left * amount > 0) {
                    updated += entry.copy(total = abs(left))
                    rest = 0.0
                } else {
                    deletedIds += entry.id
                    rest = left
                }
            }
            if (abs(rest) >= MIN_AMOUNT) added += cashItem(0L, account.account.id, item.date, rest, item.note)
        }
        return StockMoveCashChange(added, updated, deletedIds)
    }

    /** 初始餘額移動前後一樣，比較時會消掉，所以不用帶 */
    private fun cashAtEndOf(date: LocalDate, transactions: List<TransactionItem>, method: CostBasisMethod): Double {
        val base = inventoryUseCase.calculateBase(transactions.filter { it.date <= date }, method)
        return (base.cashResetBalance ?: 0.0) + base.totalCashFlow
    }

    private fun marketValue(
        symbol: String,
        trades: List<TransactionItem>,
        quotes: Map<String, StockQuote>,
        method: CostBasisMethod
    ): Double = inventoryUseCase(trades, quotes, method = method).positions[symbol]?.takeIf { it.shares > 0 }?.marketValue ?: 0.0

    private fun signedAmount(item: TransactionItem): Double = if (item.type == TransactionType.DEPOSIT) item.total else -item.total

    /** 欄位和使用者手動新增入金／出金時一樣 */
    private fun cashItem(id: Long, accountId: Long, date: LocalDate, amount: Double, note: String) = TransactionItem(
        id = id,
        accountId = accountId,
        type = if (amount > 0) TransactionType.DEPOSIT else TransactionType.WITHDRAW,
        symbol = "CASH",
        name = "現金",
        price = 0.0,
        shares = 0,
        date = date,
        fee = 0.0,
        tax = 0.0,
        note = note,
        dividend = 0.0,
        total = abs(amount),
        participatingShares = 0
    )

    private fun toCents(value: Double): Double = round(value * 100) / 100

    private class AccountView(val account: Account, val transactions: List<TransactionItem>) {
        val adjustments = transactions.filter { it.type == TransactionType.ADJUSTMENT }
        private val tradesBySymbol = transactions.filter { it.type !in CASH_TYPES }.groupBy { it.symbol }

        fun trades(symbol: String): List<TransactionItem> = tradesBySymbol[symbol].orEmpty()
    }

    private companion object {
        val TRANSFER_TYPES = setOf(TransactionType.DEPOSIT, TransactionType.WITHDRAW)
        val CASH_TYPES = TRANSFER_TYPES + TransactionType.ADJUSTMENT

        /** 差不到一分錢是浮點誤差 */
        const val MIN_AMOUNT = 0.01
        const val TEMP_ID = Long.MAX_VALUE / 2
    }
}
