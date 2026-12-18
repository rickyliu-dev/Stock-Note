package com.example.stock.core.domain.debt

import kotlinx.coroutines.flow.Flow

/** 質押和貸款紀錄（2026-12-18），存在避險資料庫 */
interface DebtRepository {

    fun observeAll(): Flow<List<DebtRecord>>

    /** id 是 0 時新增，否則修改；回傳 id */
    suspend fun save(record: DebtRecord): Long

    suspend fun delete(id: Long)
}
