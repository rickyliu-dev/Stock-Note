package com.example.stock.core.data.hedge

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface MarginRecordDao {

    /** 最新的在最前面 */
    @Query("SELECT * FROM margin_record ORDER BY date DESC, id DESC")
    fun observeAll(): Flow<List<MarginRecordEntity>>

    @Insert
    suspend fun insert(record: MarginRecordEntity): Long

    @Query("DELETE FROM margin_record WHERE id = :id")
    suspend fun deleteById(id: Long)

    /** 雜項 25：只保留最後一筆，刪掉其他全部 */
    @Query("DELETE FROM margin_record WHERE id != :id")
    suspend fun deleteAllExcept(id: Long)
}
