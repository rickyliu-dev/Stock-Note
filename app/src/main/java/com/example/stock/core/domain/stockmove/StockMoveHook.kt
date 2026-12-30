package com.example.stock.core.domain.stockmove

import kotlinx.datetime.LocalDate

/**
 * 股票換帳戶的插入點（2026-12-30）：flavor 自己的功能（例如波段季結算）要知道哪一天移了多少市值，
 * 才不會把移動看成賺賠。做法同 AccountDeletionHook，沒有提供時（basic）是空集合。
 */
interface StockMoveHook {

    /** 確認視窗要多說的話；沒有就回傳空的 */
    suspend fun noticesBefore(plan: StockMovePlan): List<StockMoveNotice> = emptyList()

    /** 核心已經移好之後呼叫 */
    suspend fun onMoved(record: StockMoveRecord) = Unit
}

/** @param isWarning 移之前最好先處理的事，畫面用警告色 */
data class StockMoveNotice(val text: String, val isWarning: Boolean = false)

/** 已經完成的一次移動 */
data class StockMoveRecord(
    val date: LocalDate,
    val sourceAccountId: Long,
    val targetAccountId: Long,
    val items: List<Item>
) {
    /** @param cashEntryIds 為了讓現金維持原樣，兩個帳戶補的入金／出金 id（新增的和改過的） */
    data class Item(
        val symbol: String,
        val name: String,
        val transactionIds: List<Long>,
        val valueOut: Double,
        val valueIn: Double,
        val cashEntryIds: List<Long>
    )
}
