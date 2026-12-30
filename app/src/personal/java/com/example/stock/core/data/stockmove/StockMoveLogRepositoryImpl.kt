package com.example.stock.core.data.stockmove

import com.example.stock.core.domain.stockmove.StockMoveLog
import com.example.stock.core.domain.stockmove.StockMoveLogRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.datetime.LocalDate

@Singleton
class StockMoveLogRepositoryImpl @Inject constructor(
    private val dao: StockMoveLogDao
) : StockMoveLogRepository {

    override fun observeAll(): Flow<List<StockMoveLog>> = dao.observeAll().map { list -> list.map { it.toModel() } }

    override suspend fun add(logs: List<StockMoveLog>) {
        dao.insertAll(logs.map { it.toEntity() })
    }

    private fun StockMoveLogEntity.toModel() = StockMoveLog(
        id = id,
        date = LocalDate.parse(date),
        symbol = symbol,
        name = name,
        sourceAccountId = sourceAccountId,
        targetAccountId = targetAccountId,
        valueOut = valueOut,
        valueIn = valueIn,
        transactionIds = transactionIds.toIds(),
        cashEntryIds = cashEntryIds.toIds()
    )

    private fun StockMoveLog.toEntity() = StockMoveLogEntity(
        id = 0L,
        date = date.toString(),
        symbol = symbol,
        name = name,
        sourceAccountId = sourceAccountId,
        targetAccountId = targetAccountId,
        valueOut = valueOut,
        valueIn = valueIn,
        transactionIds = transactionIds.joinToString(SEPARATOR),
        cashEntryIds = cashEntryIds.joinToString(SEPARATOR)
    )

    private fun String.toIds(): Set<Long> = split(SEPARATOR).mapNotNull { it.toLongOrNull() }.toSet()

    private companion object {
        const val SEPARATOR = ","
    }
}
