package com.example.stock.core.domain.stockmove

import com.example.stock.core.domain.model.Account
import com.example.stock.core.domain.model.TransactionItem
import kotlinx.datetime.LocalDate

/**
 * 把一批交易換到另一個帳戶要做的事（2026-12-30），還沒寫入。由 [StockMovePlanner] 算出來。
 *
 * @param date 移動的日期（今天）
 * @param moved 換好帳戶的交易；成本、日期、備註都不動
 * @param cashRecordCount [moved] 裡有幾筆是入金、出金、調整：使用者自己選了現金紀錄，那筆錢本來就要跟著過去，不補平
 */
data class StockMovePlan(
    val date: LocalDate,
    val source: Account,
    val target: Account,
    val moved: List<TransactionItem>,
    val stocks: List<StockMoveItem>,
    val cashRecordCount: Int
) {
    /** 來源、目標帳戶各要補幾筆入金／出金 */
    val addedToSource: Int get() = stocks.sumOf { it.sourceCash.added.size }
    val addedToTarget: Int get() = stocks.sumOf { it.targetCash.added.size }

    /** 之前移動時補的，這次抵掉或改小的 */
    val offsetEntries: Int get() = stocks.sumOf { it.sourceCash.offsetCount + it.targetCash.offsetCount }
}

/**
 * 移動的一檔股票。
 *
 * @param transactionIds 這次移動的交易
 * @param valueOut 來源帳戶因此少掉的股票市值（用現在的報價；已經賣光的是 0）
 * @param valueIn 目標帳戶因此多出來的股票市值，通常和 [valueOut] 一樣
 */
data class StockMoveItem(
    val symbol: String,
    val name: String,
    val transactionIds: List<Long>,
    val valueOut: Double,
    val valueIn: Double,
    val sourceCash: StockMoveCashChange,
    val targetCash: StockMoveCashChange
)

/**
 * 一個帳戶為了讓現金維持原樣要改的入金／出金。
 *
 * @param added 新增的（id = 0）
 * @param updated 之前移動時補的，抵掉一部分後剩下的
 * @param deletedIds 之前移動時補的，剛好全部抵掉
 */
data class StockMoveCashChange(
    val added: List<TransactionItem> = emptyList(),
    val updated: List<TransactionItem> = emptyList(),
    val deletedIds: List<Long> = emptyList()
) {
    val offsetCount: Int get() = updated.size + deletedIds.size
}
