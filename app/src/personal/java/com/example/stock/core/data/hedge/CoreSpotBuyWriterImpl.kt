package com.example.stock.core.data.hedge

import com.example.stock.core.domain.hedge.repository.CoreSpotBuyWriter
import com.example.stock.core.domain.repository.TransactionRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * 包住核心既有的 [TransactionRepository]（卡 57）。核心不改。
 * 2026-12-17 起只處理舊的收租買回連著的那筆核心現貨買進：一起刪、判斷是否已不存在。
 */
@Singleton
class CoreSpotBuyWriterImpl @Inject constructor(
    private val transactionRepository: TransactionRepository
) : CoreSpotBuyWriter {

    override suspend fun delete(coreTransactionId: Long) {
        transactionRepository.deleteTransactionById(coreTransactionId)
    }

    override fun observeExistingTransactionIds(): Flow<Set<Long>> =
        transactionRepository.transactionsDesc.map { list -> list.map { it.id }.toSet() }
}
