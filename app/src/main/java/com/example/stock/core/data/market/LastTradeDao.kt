package com.example.stock.core.data.market

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert

@Dao
interface LastTradeDao {

    /** 一個代號只有一列，整張表最多幾十列 */
    @Query("SELECT * FROM last_trades")
    suspend fun findAll(): List<LastTradeEntity>

    @Upsert
    suspend fun upsertAll(items: List<LastTradeEntity>)
}
