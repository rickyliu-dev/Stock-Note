package com.example.stock.core.domain.hedge.repository

import com.example.stock.core.domain.hedge.model.HedgeWithdrawPreset
import kotlinx.coroutines.flow.Flow

/** 出金門檻預設組的存取介面 */
interface HedgeWithdrawPresetRepository {

    /** 依新增順序 */
    fun observeAll(): Flow<List<HedgeWithdrawPreset>>

    suspend fun getById(id: Long): HedgeWithdrawPreset?

    /** @return 新那一組的 id */
    suspend fun insert(preset: HedgeWithdrawPreset): Long

    suspend fun update(preset: HedgeWithdrawPreset)

    suspend fun delete(id: Long)
}
