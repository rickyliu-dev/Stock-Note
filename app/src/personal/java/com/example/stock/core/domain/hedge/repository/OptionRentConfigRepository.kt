package com.example.stock.core.domain.hedge.repository

import com.example.stock.core.domain.hedge.model.OptionRentConfig
import kotlinx.coroutines.flow.Flow

/** 選擇權收租的參數（卡 57，固定一列）。沒有資料列時回傳 OptionRentConfig.DEFAULT */
interface OptionRentConfigRepository {

    fun observe(): Flow<OptionRentConfig>

    suspend fun save(config: OptionRentConfig)

    /** 恢復預設：刪掉資料列 */
    suspend fun reset()
}
