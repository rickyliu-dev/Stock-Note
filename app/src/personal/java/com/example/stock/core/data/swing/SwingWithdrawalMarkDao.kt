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

    @Query("SELECT * FROM swing_withdrawal_mark WHERE accountId = :accountId AND year = :year AND quarter = :quarter")
    suspend fun findByQuarter(accountId: Long, year: Int, quarter: Int): List<SwingWithdrawalMarkEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(mark: SwingWithdrawalMarkEntity)

    @Query("DELETE FROM swing_withdrawal_mark WHERE accountId = :accountId AND year = :year AND quarter = :quarter")
    suspend fun deleteByQuarter(accountId: Long, year: Int, quarter: Int)

    /** 還沒確認帳戶的舊紀錄（0）歸給某個帳戶 */
    @Query("UPDATE swing_withdrawal_mark SET accountId = :accountId WHERE accountId = 0")
    suspend fun assignLegacy(accountId: Long)
}
