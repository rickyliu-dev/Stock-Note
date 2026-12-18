package com.example.stock.core.domain.hedge.fake

import com.example.stock.core.domain.hedge.model.HedgeWithdrawPreset
import com.example.stock.core.domain.hedge.repository.HedgeWithdrawPresetRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

class FakeHedgeWithdrawPresetRepository : HedgeWithdrawPresetRepository {
    val presets = MutableStateFlow<List<HedgeWithdrawPreset>>(emptyList())
    private var nextId = 1L

    override fun observeAll(): Flow<List<HedgeWithdrawPreset>> = presets

    override suspend fun getById(id: Long): HedgeWithdrawPreset? = presets.value.firstOrNull { it.id == id }

    override suspend fun insert(preset: HedgeWithdrawPreset): Long {
        val id = nextId++
        presets.value = presets.value + preset.copy(id = id)
        return id
    }

    override suspend fun update(preset: HedgeWithdrawPreset) {
        presets.value = presets.value.map { if (it.id == preset.id) preset else it }
    }

    override suspend fun delete(id: Long) {
        presets.value = presets.value.filterNot { it.id == id }
    }
}
