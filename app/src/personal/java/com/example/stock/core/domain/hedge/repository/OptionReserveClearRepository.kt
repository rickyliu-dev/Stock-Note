package com.example.stock.core.domain.hedge.repository

import com.example.stock.core.domain.hedge.model.OptionReserveClear
import kotlinx.coroutines.flow.Flow

/** 虧損準備歸零紀錄（hedge.db 的 option_reserve_clear） */
interface OptionReserveClearRepository {

    /** 日期新的在前 */
    fun observeAll(): Flow<List<OptionReserveClear>>

    suspend fun add(clear: OptionReserveClear): Long

    suspend fun delete(id: Long)
}
