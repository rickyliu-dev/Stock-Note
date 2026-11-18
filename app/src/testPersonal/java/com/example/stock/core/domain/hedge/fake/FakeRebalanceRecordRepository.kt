package com.example.stock.core.domain.hedge.fake

import com.example.stock.core.domain.hedge.model.RebalanceRecord
import com.example.stock.core.domain.hedge.repository.RebalanceRecordRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** 和正式的 DAO 一樣，最新的排在最前面 */
class FakeRebalanceRecordRepository : RebalanceRecordRepository {
    val records = MutableStateFlow<List<RebalanceRecord>>(emptyList())
    private var nextId = 1L

    override fun observeAll(): Flow<List<RebalanceRecord>> = records

    override suspend fun add(record: RebalanceRecord): Long {
        val id = nextId++
        records.value = (records.value + record.copy(id = id))
            .sortedWith(compareByDescending<RebalanceRecord> { it.date }.thenByDescending { it.id })
        return id
    }

    override suspend fun delete(id: Long) {
        records.value = records.value.filterNot { it.id == id }
    }
}
