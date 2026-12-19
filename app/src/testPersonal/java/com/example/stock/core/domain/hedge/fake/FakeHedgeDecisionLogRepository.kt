package com.example.stock.core.domain.hedge.fake

import com.example.stock.core.domain.hedge.decision.HedgeDecisionContext
import com.example.stock.core.domain.hedge.decision.HedgeDecisionContextSource
import com.example.stock.core.domain.hedge.decision.HedgeDecisionLog
import com.example.stock.core.domain.hedge.decision.HedgeDecisionLogRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/** 測試用：決策紀錄存在記憶體 */
class FakeHedgeDecisionLogRepository : HedgeDecisionLogRepository {
    val logs = MutableStateFlow<List<HedgeDecisionLog>>(emptyList())
    private var nextId = 1L

    override fun observeAll(): Flow<List<HedgeDecisionLog>> =
        logs.map { list -> list.sortedWith(compareByDescending<HedgeDecisionLog> { it.createdAt }.thenByDescending { it.id }) }

    override suspend fun insert(log: HedgeDecisionLog): Long {
        val id = nextId++
        logs.value = logs.value + log.copy(id = id)
        return id
    }

    override suspend fun updateReason(id: Long, reason: String) {
        logs.value = logs.value.map { if (it.id == id) it.copy(reason = reason) else it }
    }

    override suspend fun delete(id: Long) {
        logs.value = logs.value.filterNot { it.id == id }
    }
}

/** 測試用：固定的維持率、避險比例；fail = true 時讀取失敗 */
class FakeHedgeDecisionContextSource(
    var context: HedgeDecisionContext = HedgeDecisionContext(),
    var fail: Boolean = false
) : HedgeDecisionContextSource {
    override suspend fun current(): HedgeDecisionContext {
        if (fail) error("讀不到")
        return context
    }
}
