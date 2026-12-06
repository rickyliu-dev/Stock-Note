package com.example.stock.core.domain.swing.repository

import com.example.stock.core.domain.swing.model.SwingAllocationBucket
import com.example.stock.core.domain.swing.model.SwingQuarter
import com.example.stock.core.domain.swing.model.SwingSettings
import com.example.stock.core.domain.swing.model.SwingSettlement
import com.example.stock.core.domain.swing.model.SwingWithdrawalMark
import kotlinx.coroutines.flow.Flow

/** 季結算自己的資料（hedge.db 的 swing_* 表，卡 41） */
interface SwingRepository {

    /** 還沒存過時是 [SwingSettings] 的預設值 */
    fun observeSettings(): Flow<SwingSettings>

    suspend fun saveSettings(settings: SwingSettings)

    /** 依排序；表是空的時候先寫入 [SwingAllocationBucket.DEFAULTS] */
    fun observeBuckets(): Flow<List<SwingAllocationBucket>>

    /** 整份換掉 */
    suspend fun saveBuckets(buckets: List<SwingAllocationBucket>)

    /** 由舊到新 */
    fun observeSettlements(): Flow<List<SwingSettlement>>

    /** 新增或修改一季（分配明細一起換掉） */
    suspend fun saveSettlement(settlement: SwingSettlement)

    suspend fun deleteSettlement(quarter: SwingQuarter)

    fun observeWithdrawalMarks(): Flow<List<SwingWithdrawalMark>>

    suspend fun findWithdrawalMarks(quarter: SwingQuarter): List<SwingWithdrawalMark>

    suspend fun addWithdrawalMark(mark: SwingWithdrawalMark)

    suspend fun deleteWithdrawalMarks(quarter: SwingQuarter)
}
