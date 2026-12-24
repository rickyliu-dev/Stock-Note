package com.example.stock.core.data.hedge

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface OptionReserveClearDao {

    /** 最新的在最前面 */
    @Query("SELECT * FROM option_reserve_clear ORDER BY date DESC, id DESC")
    fun observeAll(): Flow<List<OptionReserveClearEntity>>

    @Insert
    suspend fun insert(clear: OptionReserveClearEntity): Long

    @Query("DELETE FROM option_reserve_clear WHERE id = :id")
    suspend fun deleteById(id: Long)
}
