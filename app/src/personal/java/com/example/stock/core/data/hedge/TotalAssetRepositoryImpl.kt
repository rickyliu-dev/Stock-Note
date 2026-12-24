package com.example.stock.core.data.hedge

import com.example.stock.core.domain.totalasset.DebtRecalculationDay
import com.example.stock.core.domain.totalasset.TotalAssetManualEntry
import com.example.stock.core.domain.totalasset.TotalAssetRepository
import com.example.stock.core.domain.totalasset.TotalAssetSnapshot
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.datetime.LocalDate

@Singleton
class TotalAssetRepositoryImpl @Inject constructor(
    private val dao: TotalAssetDao
) : TotalAssetRepository {

    override fun observeSnapshots(): Flow<List<TotalAssetSnapshot>> =
        dao.observeSnapshots().map { list -> list.map { it.toDomain() } }

    override suspend fun save(snapshot: TotalAssetSnapshot) {
        dao.upsertSnapshot(snapshot.toEntity())
    }

    override suspend fun updateRecordedDebts(days: List<DebtRecalculationDay>) {
        dao.updateSnapshotDebts(days)
    }

    override fun observeManualEntries(): Flow<List<TotalAssetManualEntry>> =
        dao.observeManualEntries().map { list -> list.map { it.toDomain() } }

    override suspend fun saveManualEntry(entry: TotalAssetManualEntry, previousDate: LocalDate?) {
        dao.upsertManualEntry(entry.toEntity())
        if (previousDate != null && previousDate != entry.date) dao.deleteManualEntry(previousDate.toString())
    }

    override suspend fun deleteManualEntry(date: LocalDate) {
        dao.deleteManualEntry(date.toString())
    }

    override fun observeSelectedAccountIds(): Flow<Set<Long>?> =
        dao.observeConfig().map { config -> config?.selectedAccountIds?.let { parseIds(it) } }

    override suspend fun setSelectedAccountIds(ids: Set<Long>?) {
        dao.upsertConfig(TotalAssetConfigEntity(selectedAccountIds = ids?.sorted()?.joinToString(",")))
    }

    internal companion object {
        fun parseIds(text: String): Set<Long> =
            text.split(',').mapNotNull { it.trim().toLongOrNull() }.toSet()
    }
}

private fun TotalAssetSnapshotEntity.toDomain() = TotalAssetSnapshot(
    date = parseStoredDate(date),
    futuresEquity = futuresEquity,
    cash = cash,
    stockValue = stockValue,
    hasFuturesEquity = hasFuturesEquity,
    debt = debt
)

private fun TotalAssetSnapshot.toEntity() = TotalAssetSnapshotEntity(
    date = date.toString(),
    futuresEquity = futuresEquity,
    cash = cash,
    stockValue = stockValue,
    hasFuturesEquity = hasFuturesEquity,
    debt = debt
)

private fun TotalAssetManualEntity.toDomain() = TotalAssetManualEntry(
    date = parseStoredDate(date),
    total = total,
    debt = debt
)

private fun TotalAssetManualEntry.toEntity() = TotalAssetManualEntity(
    date = date.toString(),
    total = total,
    debt = debt
)
