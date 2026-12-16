package com.example.stock.core.data.hedge

import com.example.stock.core.domain.hedge.model.OptionIncomeTransfer
import com.example.stock.core.domain.hedge.model.OptionIncomeTransferKind
import com.example.stock.core.domain.hedge.repository.OptionIncomeTransferRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Singleton
class OptionIncomeTransferRepositoryImpl @Inject constructor(
    private val dao: OptionIncomeTransferDao
) : OptionIncomeTransferRepository {

    override fun observeAll(): Flow<List<OptionIncomeTransfer>> =
        dao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun getById(id: Long): OptionIncomeTransfer? = dao.getById(id)?.toDomain()

    override suspend fun add(transfer: OptionIncomeTransfer): Long = dao.insert(transfer.toEntity())

    override suspend fun getByFuturesTransferId(futuresTransferId: Long): List<OptionIncomeTransfer> =
        dao.getByFuturesTransferId(futuresTransferId).map { it.toDomain() }

    override suspend fun update(transfer: OptionIncomeTransfer) = dao.update(transfer.toEntity())

    override suspend fun delete(id: Long) = dao.deleteById(id)
}

private fun OptionIncomeTransferEntity.toDomain() = OptionIncomeTransfer(
    id = id,
    date = parseStoredDate(date),
    // 不認得的值當成可花，不讓整個清單讀取失敗
    kind = OptionIncomeTransferKind.entries.firstOrNull { it.name == kind } ?: OptionIncomeTransferKind.SPEND,
    amount = amount,
    note = note,
    coreTransactionId = coreTransactionId,
    futuresTransferId = futuresTransferId
)

private fun OptionIncomeTransfer.toEntity() = OptionIncomeTransferEntity(
    id = id,
    date = date.toString(),
    kind = kind.name,
    amount = amount,
    note = note,
    coreTransactionId = coreTransactionId,
    futuresTransferId = futuresTransferId
)
