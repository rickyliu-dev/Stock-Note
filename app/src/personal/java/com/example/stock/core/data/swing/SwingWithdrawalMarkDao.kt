package com.example.stock.core.data.swing

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SwingWithdrawalMarkDao {

    @Query("SELECT * FROM swing_withdrawal_mark")
    fun observeAll(): Flow<List<SwingWithdrawalMarkEntity>>

    @Query("SELECT * FROM swing_withdrawal_mark WHERE year = :year AND quarter = :quarter")
    suspend fun findByQuarter(year: Int, quarter: Int): List<SwingWithdrawalMarkEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(mark: SwingWithdrawalMarkEntity)

    @Query("DELETE FROM swing_withdrawal_mark WHERE year = :year AND quarter = :quarter")
    suspend fun deleteByQuarter(year: Int, quarter: Int)
}
