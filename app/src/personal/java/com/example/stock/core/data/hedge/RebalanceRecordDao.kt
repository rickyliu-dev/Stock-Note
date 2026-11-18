package com.example.stock.core.data.hedge

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface RebalanceRecordDao {

    /** 最新的在最前面；第一筆就是「上次再平衡」 */
    @Query("SELECT * FROM rebalance_record ORDER BY date DESC, id DESC")
    fun observeAll(): Flow<List<RebalanceRecordEntity>>

    @Insert
    suspend fun insert(record: RebalanceRecordEntity): Long

    @Query("DELETE FROM rebalance_record WHERE id = :id")
    suspend fun deleteById(id: Long)
}
