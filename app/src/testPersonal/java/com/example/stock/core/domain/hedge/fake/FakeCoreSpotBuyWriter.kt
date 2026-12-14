package com.example.stock.core.domain.hedge.fake

import com.example.stock.core.domain.hedge.repository.CoreSpotBuyWriter
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.datetime.LocalDate

/** 假的核心現貨買進寫入（卡 57 收租買回）；手續費固定回傳 [estimatedFee] */
class FakeCoreSpotBuyWriter(var estimatedFee: Long = 20L) : CoreSpotBuyWriter {

    data class Entry(
        val accountId: Long,
        val date: LocalDate,
        val symbol: String,
        val name: String,
        val priceTimes100: Long,
        val shares: Long,
        val fee: Long,
        val total: Long,
        val note: String
    )

    val entries = MutableStateFlow<Map<Long, Entry>>(emptyMap())
    var failOnInsert = false
    private var nextId = 100L

    override suspend fun estimateFee(symbol: String, priceTimes100: Long, shares: Long): Long = estimatedFee

    override suspend fun insert(
        accountId: Long,
        date: LocalDate,
        symbol: String,
        name: String,
        priceTimes100: Long,
        shares: Long,
        fee: Long,
        total: Long,
        note: String
    ): Long {
        if (failOnInsert) throw IllegalStateException("核心寫入失敗")
        val id = nextId++
        entries.value = entries.value + (id to Entry(accountId, date, symbol, name, priceTimes100, shares, fee, total, note))
        return id
    }

    override suspend fun delete(coreTransactionId: Long) {
        entries.value = entries.value - coreTransactionId
    }

    override fun observeExistingTransactionIds(): Flow<Set<Long>> = entries.map { it.keys }
}
