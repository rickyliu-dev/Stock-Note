package com.example.stock.core.data.hedge

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface OptionSpreadDao {

    @Query("SELECT * FROM option_spread ORDER BY openDate DESC, id DESC")
    fun observeAll(): Flow<List<OptionSpreadEntity>>

    @Query("SELECT * FROM option_spread WHERE id = :id")
    suspend fun getById(id: Long): OptionSpreadEntity?

    @Insert
    suspend fun insert(spread: OptionSpreadEntity): Long

    @Update
    suspend fun update(spread: OptionSpreadEntity)

    @Query("DELETE FROM option_spread WHERE id = :id")
    suspend fun deleteById(id: Long)
}
