package com.example.stock.core.domain.hedge.fake

import com.example.stock.core.domain.hedge.model.HedgeRatioPreset
import com.example.stock.core.domain.hedge.repository.HedgeRatioPresetRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

class FakeHedgeRatioPresetRepository : HedgeRatioPresetRepository {
    val presets = MutableStateFlow<List<HedgeRatioPreset>>(emptyList())
    private var nextId = 1L

    override fun observeAll(): Flow<List<HedgeRatioPreset>> = presets

    override suspend fun getById(id: Long): HedgeRatioPreset? = presets.value.firstOrNull { it.id == id }

    override suspend fun insert(preset: HedgeRatioPreset): Long {
        val id = nextId++
        presets.value = presets.value + preset.copy(id = id)
        return id
    }

    override suspend fun update(preset: HedgeRatioPreset) {
        presets.value = presets.value.map { if (it.id == preset.id) preset else it }
    }

    override suspend fun delete(id: Long) {
        presets.value = presets.value.filterNot { it.id == id }
    }
}
