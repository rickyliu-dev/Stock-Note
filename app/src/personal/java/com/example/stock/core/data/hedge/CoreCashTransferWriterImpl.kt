package com.example.stock.core.data.hedge

import com.example.stock.core.domain.hedge.model.FuturesCashTransferDirection
import com.example.stock.core.domain.hedge.repository.CoreCashTransferWriter
import com.example.stock.core.domain.model.TransactionItem
import com.example.stock.core.domain.model.TransactionType
import com.example.stock.core.domain.repository.TransactionRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.datetime.LocalDate

/**
 * 包住核心既有的 [TransactionRepository]，在現金帳戶寫入出入金的另一半（卡 56）。核心不改。
 * 欄位和使用者在核心手動新增入金／出金時一樣（AddTransactionViewModel）：代號 CASH、名稱「現金」、金額放 total，其他數字 0。
 */
@Singleton
class CoreCashTransferWriterImpl @Inject constructor(
    private val transactionRepository: TransactionRepository
) : CoreCashTransferWriter {

    override suspend fun insert(
        accountId: Long,
        date: LocalDate,
        direction: FuturesCashTransferDirection,
        amount: Long,
        note: String
    ): Long = transactionRepository.insert(cashItem(0L, accountId, date, direction, amount, note))

    override suspend fun update(
        coreTransactionId: Long,
        accountId: Long,
        date: LocalDate,
        direction: FuturesCashTransferDirection,
        amount: Long,
        note: String
    ): Boolean {
        if (transactionRepository.getTransactionItemById(coreTransactionId) == null) return false
        transactionRepository.upsert(cashItem(coreTransactionId, accountId, date, direction, amount, note))
        return true
    }

    override suspend fun delete(coreTransactionId: Long) {
        transactionRepository.deleteTransactionById(coreTransactionId)
    }

    override fun observeExistingTransactionIds(): Flow<Set<Long>> =
        transactionRepository.transactionsDesc.map { list -> list.map { it.id }.toSet() }

    private fun cashItem(
        id: Long,
        accountId: Long,
        date: LocalDate,
        direction: FuturesCashTransferDirection,
        amount: Long,
        note: String
    ) = TransactionItem(
        id = id,
        accountId = accountId,
        // 期貨出金 = 錢進現金帳戶（入金）；期貨入金 = 錢從現金帳戶出去（出金）
        type = when (direction) {
            FuturesCashTransferDirection.WITHDRAW -> TransactionType.DEPOSIT
            FuturesCashTransferDirection.DEPOSIT -> TransactionType.WITHDRAW
        },
        symbol = "CASH",
        name = "現金",
        price = 0.0,
        shares = 0,
        date = date,
        fee = 0.0,
        tax = 0.0,
        note = note,
        dividend = 0.0,
        total = amount.toDouble(),
        participatingShares = 0
    )
}
