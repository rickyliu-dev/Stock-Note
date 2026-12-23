package com.example.stock.core.data.hedge

import com.example.stock.core.domain.hedge.model.FuturesCashTransfer
import com.example.stock.core.domain.hedge.model.FuturesCashTransferDirection
import com.example.stock.core.domain.hedge.repository.FuturesCashTransferRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Singleton
class FuturesCashTransferRepositoryImpl @Inject constructor(
    private val dao: FuturesCashTransferDao
) : FuturesCashTransferRepository {

    override fun observeAll(): Flow<List<FuturesCashTransfer>> =
        dao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun getById(id: Long): FuturesCashTransfer? = dao.getById(id)?.toDomain()

    override suspend fun add(transfer: FuturesCashTransfer): Long = dao.insert(transfer.toEntity())

    override suspend fun update(transfer: FuturesCashTransfer) = dao.update(transfer.toEntity())

    override suspend fun delete(id: Long) = dao.deleteById(id)
}

private fun FuturesCashTransferEntity.toDomain() = FuturesCashTransfer(
    id = id,
    date = parseStoredDate(date),
    // 不認得的值當成出金，不讓整個清單讀取失敗
    direction = FuturesCashTransferDirection.entries.firstOrNull { it.name == direction } ?: FuturesCashTransferDirection.WITHDRAW,
    amount = amount,
    cashAccountId = cashAccountId,
    coreTransactionId = coreTransactionId,
    note = note,
    rewardAmount = rewardAmount,
    rewardPct = rewardPct
)

private fun FuturesCashTransfer.toEntity() = FuturesCashTransferEntity(
    id = id,
    date = date.toString(),
    direction = direction.name,
    amount = amount,
    cashAccountId = cashAccountId,
    coreTransactionId = coreTransactionId,
    note = note,
    rewardAmount = rewardAmount,
    rewardPct = rewardPct
)
