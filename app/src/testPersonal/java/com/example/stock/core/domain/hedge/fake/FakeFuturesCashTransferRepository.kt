package com.example.stock.core.domain.hedge.fake

import com.example.stock.core.domain.hedge.model.FuturesCashTransfer
import com.example.stock.core.domain.hedge.repository.FuturesCashTransferRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** 和正式的 DAO 一樣，最新的排在最前面；failOnAdd／failOnUpdate 模擬 hedge 寫入失敗 */
class FakeFuturesCashTransferRepository : FuturesCashTransferRepository {
    val transfers = MutableStateFlow<List<FuturesCashTransfer>>(emptyList())
    var failOnAdd = false
    var failOnUpdate = false
    private var nextId = 1L

    override fun observeAll(): Flow<List<FuturesCashTransfer>> = transfers

    override suspend fun getById(id: Long): FuturesCashTransfer? = transfers.value.firstOrNull { it.id == id }

    override suspend fun add(transfer: FuturesCashTransfer): Long {
        if (failOnAdd) throw IllegalStateException("hedge 寫入失敗")
        val id = nextId++
        set(transfers.value + transfer.copy(id = id))
        return id
    }

    override suspend fun update(transfer: FuturesCashTransfer) {
        if (failOnUpdate) throw IllegalStateException("hedge 寫入失敗")
        set(transfers.value.map { if (it.id == transfer.id) transfer else it })
    }

    override suspend fun delete(id: Long) {
        set(transfers.value.filterNot { it.id == id })
    }

    private fun set(list: List<FuturesCashTransfer>) {
        transfers.value = list.sortedWith(compareByDescending<FuturesCashTransfer> { it.date }.thenByDescending { it.id })
    }
}
