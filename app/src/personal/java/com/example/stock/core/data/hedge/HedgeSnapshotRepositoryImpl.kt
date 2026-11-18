package com.example.stock.core.data.hedge

import com.example.stock.core.domain.hedge.model.HedgeSnapshot
import com.example.stock.core.domain.hedge.repository.HedgeSnapshotRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.datetime.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class HedgeSnapshotRepositoryImpl @Inject constructor(
    private val dao: HedgeSnapshotDao
) : HedgeSnapshotRepository {

    override fun observeAll(): Flow<List<HedgeSnapshot>> =
        dao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun save(snapshot: HedgeSnapshot) {
        dao.upsert(snapshot.toEntity())
    }

    override suspend fun delete(date: LocalDate) {
        dao.deleteByDate(date.toString())
    }
}

private fun HedgeSnapshotEntity.toDomain() = HedgeSnapshot(
    date = parseStoredDate(date),
    weightedBaseValue = weightedBaseValue,
    shortNotional = shortNotional,
    ratioBp = ratioBp,
    shortLots = shortLots,
    maintenancePct = maintenancePct
)

private fun HedgeSnapshot.toEntity() = HedgeSnapshotEntity(
    date = date.toString(),
    weightedBaseValue = weightedBaseValue,
    shortNotional = shortNotional,
    ratioBp = ratioBp,
    shortLots = shortLots,
    maintenancePct = maintenancePct
)
