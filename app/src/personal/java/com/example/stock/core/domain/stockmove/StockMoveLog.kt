package com.example.stock.core.domain.stockmove

import kotlinx.coroutines.flow.Flow
import kotlinx.datetime.LocalDate

/**
 * 一檔股票換帳戶的紀錄（HedgeDatabase v43，2026-12-30）。
 *
 * 核心只看得出「交易現在在哪個帳戶」，看不出哪一天搬過去的；補的現金紀錄又記在原本的交易日。
 * 波段季結算和整體資產要的是「搬的那天，帶走多少市值」：照市值算移出、移入，搬以前的賺賠留在原帳戶，之後的算新帳戶的。
 *
 * @param valueOut 來源帳戶少掉的市值（元）
 * @param valueIn 目標帳戶多出來的市值（元），通常和 [valueOut] 一樣
 * @param transactionIds 搬過去的交易
 * @param cashEntryIds 為了讓現金維持原樣，兩個帳戶補的入金／出金；不是真的有錢進出，算出入金時要跳過
 */
data class StockMoveLog(
    val id: Long = 0L,
    val date: LocalDate,
    val symbol: String,
    val name: String,
    val sourceAccountId: Long,
    val targetAccountId: Long,
    val valueOut: Long,
    val valueIn: Long,
    val transactionIds: Set<Long>,
    val cashEntryIds: Set<Long>
) {
    /** 對某個帳戶來說的資金進出：移入 +、移出 −；不相干的帳戶是 0 */
    fun flowOf(accountId: Long): Long = when (accountId) {
        sourceAccountId -> -valueOut
        targetAccountId -> valueIn
        else -> 0L
    }
}

fun List<StockMoveLog>.allCashEntryIds(): Set<Long> = flatMap { it.cashEntryIds }.toSet()

/**
 * 不是這個帳戶自己買的、從別的帳戶搬進來的交易。
 * 本來就在這裡、搬出去又搬回來的不算：看這筆交易第一次出現在紀錄裡時是搬進來還是搬出去。
 */
fun List<StockMoveLog>.idsMovedInto(accountId: Long): Set<Long> {
    val firstWasIncoming = mutableMapOf<Long, Boolean>()
    filter { it.sourceAccountId == accountId || it.targetAccountId == accountId }.sortedBy { it.id }.forEach { log ->
        log.transactionIds.forEach { id -> firstWasIncoming.getOrPut(id) { log.targetAccountId == accountId } }
    }
    return firstWasIncoming.filterValues { it }.keys
}

interface StockMoveLogRepository {

    /** 由舊到新 */
    fun observeAll(): Flow<List<StockMoveLog>>

    suspend fun add(logs: List<StockMoveLog>)
}
