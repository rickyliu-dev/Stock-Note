package com.example.stock.core.domain.hedge.fake

import com.example.stock.core.domain.hedge.model.FuturesPosition
import com.example.stock.core.domain.hedge.repository.FuturesPositionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

class FakeFuturesPositionRepository : FuturesPositionRepository {
    val positions = MutableStateFlow<List<FuturesPosition>>(emptyList())
    private var nextId = 1L

    /** splitClose 被呼叫的次數，用來確認部分平倉走的是「同一個 transaction」那條路 */
    var splitCloseCalls = 0
        private set

    override fun observeAll(): Flow<List<FuturesPosition>> = positions

    override suspend fun getById(id: Long): FuturesPosition? = positions.value.firstOrNull { it.id == id }

    override suspend fun countByContract(contractCode: String): Int =
        positions.value.count { it.contractCode == contractCode }

    override suspend fun insert(position: FuturesPosition): Long {
        val id = nextId++
        positions.value = positions.value + position.copy(id = id)
        return id
    }

    override suspend fun update(position: FuturesPosition) {
        positions.value = positions.value.map { if (it.id == position.id) position else it }
    }

    override suspend fun delete(id: Long) {
        positions.value = positions.value.filterNot { it.id == id }
    }

    override suspend fun splitClose(closedPart: FuturesPosition, remainingPart: FuturesPosition) {
        splitCloseCalls++
        update(closedPart)
        insert(remainingPart)
    }
}
