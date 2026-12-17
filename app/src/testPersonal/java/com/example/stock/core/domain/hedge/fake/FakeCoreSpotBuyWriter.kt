package com.example.stock.core.domain.hedge.fake

import com.example.stock.core.domain.hedge.repository.CoreSpotBuyWriter
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/** 假的核心現貨買進（舊的收租買回連著的那筆）；[entries] 的 key 是核心交易 id */
class FakeCoreSpotBuyWriter : CoreSpotBuyWriter {

    val entries = MutableStateFlow<Set<Long>>(emptySet())

    override suspend fun delete(coreTransactionId: Long) {
        entries.value = entries.value - coreTransactionId
    }

    override fun observeExistingTransactionIds(): Flow<Set<Long>> = entries
}
