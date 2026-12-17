package com.example.stock.core.domain.hedge.repository

import com.example.stock.core.domain.hedge.model.HedgeRatioPreset
import kotlinx.coroutines.flow.Flow

/** 空單比例預設組的存取介面 */
interface HedgeRatioPresetRepository {

    /** 依新增順序 */
    fun observeAll(): Flow<List<HedgeRatioPreset>>

    suspend fun getById(id: Long): HedgeRatioPreset?

    /** @return 新那一組的 id */
    suspend fun insert(preset: HedgeRatioPreset): Long

    suspend fun update(preset: HedgeRatioPreset)

    suspend fun delete(id: Long)
}
