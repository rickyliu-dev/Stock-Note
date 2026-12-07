package com.example.stock.core.domain.hedge.fake

import com.example.stock.core.domain.hedge.model.MarginRecord
import com.example.stock.core.domain.hedge.repository.MarginRecordRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** 和正式的 DAO 一樣，最新的排在最前面 */
class FakeMarginRecordRepository : MarginRecordRepository {
    val records = MutableStateFlow<List<MarginRecord>>(emptyList())
    private var nextId = 1L

    override fun observeAll(): Flow<List<MarginRecord>> = records

    override suspend fun add(record: MarginRecord): Long {
        val id = nextId++
        records.value = (records.value + record.copy(id = id))
            .sortedWith(compareByDescending<MarginRecord> { it.date }.thenByDescending { it.id })
        return id
    }

    override suspend fun delete(id: Long) {
        records.value = records.value.filterNot { it.id == id }
    }

    override suspend fun deleteAllExcept(id: Long) {
        records.value = records.value.filter { it.id == id }
    }
}
