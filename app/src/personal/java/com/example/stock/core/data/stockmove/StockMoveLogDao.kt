package com.example.stock.core.data.stockmove

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface StockMoveLogDao {

    @Query("SELECT * FROM stock_move ORDER BY id")
    fun observeAll(): Flow<List<StockMoveLogEntity>>

    @Insert
    suspend fun insertAll(logs: List<StockMoveLogEntity>)
}
