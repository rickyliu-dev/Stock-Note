package com.example.stock.core.data.hedge

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface HedgeWithdrawPresetDao {

    @Query("SELECT * FROM hedge_withdraw_preset ORDER BY id")
    fun observeAll(): Flow<List<HedgeWithdrawPresetEntity>>

    @Query("SELECT * FROM hedge_withdraw_preset WHERE id = :id")
    suspend fun getById(id: Long): HedgeWithdrawPresetEntity?

    @Insert
    suspend fun insert(preset: HedgeWithdrawPresetEntity): Long

    @Update
    suspend fun update(preset: HedgeWithdrawPresetEntity)

    @Query("DELETE FROM hedge_withdraw_preset WHERE id = :id")
    suspend fun delete(id: Long)
}
