package com.example.stock.core.data.hedge

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface HedgeRatioPresetDao {

    @Query("SELECT * FROM hedge_ratio_preset ORDER BY id")
    fun observeAll(): Flow<List<HedgeRatioPresetEntity>>

    @Query("SELECT * FROM hedge_ratio_preset WHERE id = :id")
    suspend fun getById(id: Long): HedgeRatioPresetEntity?

    @Insert
    suspend fun insert(preset: HedgeRatioPresetEntity): Long

    @Update
    suspend fun update(preset: HedgeRatioPresetEntity)

    @Query("DELETE FROM hedge_ratio_preset WHERE id = :id")
    suspend fun delete(id: Long)
}
