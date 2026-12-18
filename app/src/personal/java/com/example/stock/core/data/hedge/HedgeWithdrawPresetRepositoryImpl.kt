package com.example.stock.core.data.hedge

import com.example.stock.core.domain.hedge.model.HedgeWithdrawPreset
import com.example.stock.core.domain.hedge.repository.HedgeWithdrawPresetRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class HedgeWithdrawPresetRepositoryImpl @Inject constructor(
    private val dao: HedgeWithdrawPresetDao
) : HedgeWithdrawPresetRepository {

    override fun observeAll(): Flow<List<HedgeWithdrawPreset>> =
        dao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun getById(id: Long): HedgeWithdrawPreset? = dao.getById(id)?.toDomain()

    override suspend fun insert(preset: HedgeWithdrawPreset): Long = dao.insert(preset.toEntity().copy(id = 0L))

    override suspend fun update(preset: HedgeWithdrawPreset) {
        dao.update(preset.toEntity())
    }

    override suspend fun delete(id: Long) {
        dao.delete(id)
    }
}

private fun HedgeWithdrawPresetEntity.toDomain() = HedgeWithdrawPreset(
    id = id,
    name = name,
    maintenanceFloorPct = maintenanceFloorPct,
    maintenanceBasePct = maintenanceBasePct,
    withdrawTriggerPct = withdrawTriggerPct
)

private fun HedgeWithdrawPreset.toEntity() = HedgeWithdrawPresetEntity(
    id = id,
    name = name,
    maintenanceFloorPct = maintenanceFloorPct,
    maintenanceBasePct = maintenanceBasePct,
    withdrawTriggerPct = withdrawTriggerPct
)
