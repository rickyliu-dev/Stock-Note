package com.example.stock.core.domain.hedge.fake

import com.example.stock.core.domain.hedge.model.OptionSpread
import com.example.stock.core.domain.hedge.repository.OptionSpreadRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** 卡 57：收租價差的假 repository，id 從 1 開始 */
class FakeOptionSpreadRepository : OptionSpreadRepository {
    val spreads = MutableStateFlow<List<OptionSpread>>(emptyList())
    private var nextId = 1L

    override fun observeAll(): Flow<List<OptionSpread>> = spreads

    override suspend fun getById(id: Long): OptionSpread? = spreads.value.firstOrNull { it.id == id }

    override suspend fun add(spread: OptionSpread): Long {
        val id = nextId++
        spreads.value = spreads.value + spread.copy(id = id)
        return id
    }

    override suspend fun update(spread: OptionSpread) {
        spreads.value = spreads.value.map { if (it.id == spread.id) spread else it }
    }

    override suspend fun delete(id: Long) {
        spreads.value = spreads.value.filterNot { it.id == id }
    }
}
