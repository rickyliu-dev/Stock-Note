package com.example.stock.core.domain.hedge.repository

import com.example.stock.core.domain.hedge.model.MarginRecord
import kotlinx.coroutines.flow.Flow

/** 維持率紀錄的存取介面 */
interface MarginRecordRepository {

    /** 全部紀錄，最新的在最前面 */
    fun observeAll(): Flow<List<MarginRecord>>

    suspend fun add(record: MarginRecord): Long

    suspend fun delete(id: Long)

    /** 刪掉 [id] 以外的全部紀錄（雜項 25：只保留最後一筆） */
    suspend fun deleteAllExcept(id: Long)
}
