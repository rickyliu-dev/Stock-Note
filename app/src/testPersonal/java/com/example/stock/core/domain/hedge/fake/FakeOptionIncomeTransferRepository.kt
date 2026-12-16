package com.example.stock.core.domain.hedge.fake

import com.example.stock.core.domain.hedge.model.OptionIncomeTransfer
import com.example.stock.core.domain.hedge.repository.OptionIncomeTransferRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/** 假的收租可花／買回／捐款紀錄（卡 57） */
class FakeOptionIncomeTransferRepository : OptionIncomeTransferRepository {

    val items = MutableStateFlow<List<OptionIncomeTransfer>>(emptyList())
    var failOnAdd = false
    var failOnUpdate = false
    private var nextId = 1L

    override fun observeAll(): Flow<List<OptionIncomeTransfer>> = items.map { list -> list.sortedByDescending { it.date } }

    override suspend fun getById(id: Long): OptionIncomeTransfer? = items.value.firstOrNull { it.id == id }

    override suspend fun add(transfer: OptionIncomeTransfer): Long {
        if (failOnAdd) throw IllegalStateException("寫入失敗")
        val id = nextId++
        items.value = items.value + transfer.copy(id = id)
        return id
    }

    override suspend fun getByFuturesTransferId(futuresTransferId: Long): List<OptionIncomeTransfer> =
        items.value.filter { it.futuresTransferId == futuresTransferId }

    override suspend fun update(transfer: OptionIncomeTransfer) {
        if (failOnUpdate) throw IllegalStateException("寫入失敗")
        items.value = items.value.map { if (it.id == transfer.id) transfer else it }
    }

    override suspend fun delete(id: Long) {
        items.value = items.value.filterNot { it.id == id }
    }
}
