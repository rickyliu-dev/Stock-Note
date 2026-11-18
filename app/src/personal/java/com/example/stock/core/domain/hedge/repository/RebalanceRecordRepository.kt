package com.example.stock.core.domain.hedge.repository

import com.example.stock.core.domain.hedge.model.RebalanceRecord
import kotlinx.coroutines.flow.Flow

/** 再平衡紀錄的存取介面 */
interface RebalanceRecordRepository {

    /** 全部紀錄，最新的在最前面；第一筆就是「上次再平衡」 */
    fun observeAll(): Flow<List<RebalanceRecord>>

    suspend fun add(record: RebalanceRecord): Long

    suspend fun delete(id: Long)
}
