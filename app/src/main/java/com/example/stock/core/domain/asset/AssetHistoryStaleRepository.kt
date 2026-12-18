package com.example.stock.core.domain.asset

import kotlinx.coroutines.flow.Flow
import kotlinx.datetime.LocalDate

/**
 * 記住每個帳戶的資產走勢從哪天起過期（2026-12-18 使用者決定）：
 * 交易新增、修改、刪除、匯入後不自動重算（可能一次改很多筆），只記下最早受影響的日期，
 * 首頁顯示提醒，使用者按「重算」才清掉那天以後的走勢點再補回。
 */
interface AssetHistoryStaleRepository {

    /** 這個帳戶走勢從哪天起過期；null 代表沒有過期 */
    fun staleFrom(accountId: Long): Flow<LocalDate?>

    /** 記下過期日期；已經有更早的日期就保留更早的 */
    suspend fun markStale(accountId: Long, from: LocalDate)

    /** 重算或清除走勢後取消提醒 */
    suspend fun clearStale(accountId: Long)
}
