package com.example.stock.core.data.hedge

import com.example.stock.core.domain.hedge.model.HedgeRatioPreset
import com.example.stock.core.domain.hedge.repository.HedgeRatioPresetRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class HedgeRatioPresetRepositoryImpl @Inject constructor(
    private val dao: HedgeRatioPresetDao
) : HedgeRatioPresetRepository {

    override fun observeAll(): Flow<List<HedgeRatioPreset>> =
        dao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun getById(id: Long): HedgeRatioPreset? = dao.getById(id)?.toDomain()

    override suspend fun insert(preset: HedgeRatioPreset): Long = dao.insert(preset.toEntity().copy(id = 0L))

    override suspend fun update(preset: HedgeRatioPreset) {
        dao.update(preset.toEntity())
    }

    override suspend fun delete(id: Long) {
        dao.delete(id)
    }
}

private fun HedgeRatioPresetEntity.toDomain() = HedgeRatioPreset(
    id = id,
    name = name,
    lowerBandBp = lowerBandBp,
    targetBp = targetBp,
    upperBandBp = upperBandBp
)

private fun HedgeRatioPreset.toEntity() = HedgeRatioPresetEntity(
    id = id,
    name = name,
    lowerBandBp = lowerBandBp,
    targetBp = targetBp,
    upperBandBp = upperBandBp
)
