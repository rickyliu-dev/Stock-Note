package com.example.stock.core.data.hedge

import com.example.stock.core.domain.hedge.decision.HedgeDecisionKind
import com.example.stock.core.domain.hedge.decision.HedgeDecisionLog
import com.example.stock.core.domain.hedge.decision.HedgeDecisionLogRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.datetime.Instant

@Singleton
class HedgeDecisionLogRepositoryImpl @Inject constructor(
    private val dao: HedgeDecisionLogDao
) : HedgeDecisionLogRepository {

    override fun observeAll(): Flow<List<HedgeDecisionLog>> =
        dao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun insert(log: HedgeDecisionLog): Long = dao.insert(log.toEntity().copy(id = 0L))

    override suspend fun updateReason(id: Long, reason: String) {
        dao.updateReason(id, reason)
    }

    override suspend fun delete(id: Long) {
        dao.delete(id)
    }
}

internal fun HedgeDecisionLogEntity.toDomain() = HedgeDecisionLog(
    id = id,
    date = parseStoredDate(date),
    createdAt = Instant.fromEpochMilliseconds(createdAtEpochMs),
    // 不認得的種類（不應該發生）當成空單比例，不讓整個清單讀取失敗
    kind = HedgeDecisionKind.entries.firstOrNull { it.name == kind } ?: HedgeDecisionKind.RATIO,
    fromPresetId = fromPresetId,
    fromName = fromName,
    fromSummary = fromSummary,
    toPresetId = toPresetId,
    toName = toName,
    toSummary = toSummary,
    reason = reason,
    maintenancePctTimes100 = maintenancePctTimes100,
    hedgeRatioBp = hedgeRatioBp
)

internal fun HedgeDecisionLog.toEntity() = HedgeDecisionLogEntity(
    id = id,
    date = date.toString(),
    createdAtEpochMs = createdAt.toEpochMilliseconds(),
    kind = kind.name,
    fromPresetId = fromPresetId,
    fromName = fromName,
    fromSummary = fromSummary,
    toPresetId = toPresetId,
    toName = toName,
    toSummary = toSummary,
    reason = reason,
    maintenancePctTimes100 = maintenancePctTimes100,
    hedgeRatioBp = hedgeRatioBp
)
