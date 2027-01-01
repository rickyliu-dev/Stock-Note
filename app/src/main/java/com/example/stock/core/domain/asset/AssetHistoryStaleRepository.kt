package com.example.stock.core.domain.asset

import kotlinx.coroutines.flow.Flow
import kotlinx.datetime.LocalDate

/**
 * 記住每個帳戶的資產走勢從哪天起過期（2026-12-18 使用者決定）：
 * 交易新增、修改、刪除、匯入後不自動重算（可能一次改很多筆），只記下最早受影響的日期，
 * 首頁顯示提醒，使用者按「重算」才清掉那天以後的走勢點再補回。
 * 2027-01-01：當天記、當天的點也重寫過的交易不留記號，見 [AssetStaleMark]。
 */
interface AssetHistoryStaleRepository {

    /** 這個帳戶走勢從哪天起過期；null 代表沒有過期 */
    fun staleFrom(accountId: Long): Flow<LocalDate?>

    /** 記下過期日期；已經有更早的日期就保留更早的 */
    suspend fun markStale(accountId: Long, from: LocalDate)

    /** 還沒重寫到走勢點的最近一次改動；寫今天的點之前先讀，寫完交給 [onSnapshotRecorded] */
    suspend fun pendingChangeId(accountId: Long): String?

    /** 用最新的交易寫好 [date]（今天）的點；[changeId] 和現在記的不同代表中間又改過，記號不動 */
    suspend fun onSnapshotRecorded(accountId: Long, date: LocalDate, changeId: String?)

    /** 按「重算」清掉 [clearedFrom] 到昨天的點之後呼叫；只留下還沒處理到的改動 */
    suspend fun onRecompute(accountId: Long, clearedFrom: LocalDate, today: LocalDate)

    /** 清除整個走勢後取消提醒 */
    suspend fun clearStale(accountId: Long)
}
