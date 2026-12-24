package com.example.stock.core.domain.hedge.fake

import com.example.stock.core.domain.hedge.model.OptionReserveClear
import com.example.stock.core.domain.hedge.repository.OptionReserveClearRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** 虧損準備歸零紀錄的假 repository，id 從 1 開始 */
class FakeOptionReserveClearRepository : OptionReserveClearRepository {
    val clears = MutableStateFlow<List<OptionReserveClear>>(emptyList())
    private var nextId = 1L

    override fun observeAll(): Flow<List<OptionReserveClear>> = clears

    override suspend fun add(clear: OptionReserveClear): Long {
        val id = nextId++
        clears.value = clears.value + clear.copy(id = id)
        return id
    }

    override suspend fun delete(id: Long) {
        clears.value = clears.value.filterNot { it.id == id }
    }
}
