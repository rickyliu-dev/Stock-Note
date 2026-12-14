package com.example.stock.core.domain.hedge.repository

import com.example.stock.core.domain.hedge.model.OptionSpread
import kotlinx.coroutines.flow.Flow

/** 收租價差（卡 57，hedge.db 的 option_spread） */
interface OptionSpreadRepository {

    fun observeAll(): Flow<List<OptionSpread>>

    suspend fun getById(id: Long): OptionSpread?

    suspend fun add(spread: OptionSpread): Long

    suspend fun update(spread: OptionSpread)

    suspend fun delete(id: Long)
}
