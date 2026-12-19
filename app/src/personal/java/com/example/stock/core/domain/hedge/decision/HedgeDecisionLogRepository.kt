package com.example.stock.core.domain.hedge.decision

import kotlinx.coroutines.flow.Flow

/** 避險決策紀錄的存取介面（2026-12-19） */
interface HedgeDecisionLogRepository {

    /** 新的在前（同一天依時間） */
    fun observeAll(): Flow<List<HedgeDecisionLog>>

    /** @return 新那一筆的 id */
    suspend fun insert(log: HedgeDecisionLog): Long

    suspend fun updateReason(id: Long, reason: String)

    suspend fun delete(id: Long)
}

/** 讀切換當下的維持率和避險比例；實作包住 ObserveHedgeOverviewUseCase，測試可以換成固定值 */
interface HedgeDecisionContextSource {
    suspend fun current(): HedgeDecisionContext
}
