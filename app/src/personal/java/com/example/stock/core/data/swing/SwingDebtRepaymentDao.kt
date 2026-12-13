package com.example.stock.core.data.swing

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SwingDebtRepaymentDao {

    @Query("SELECT * FROM swing_debt_repayment ORDER BY date, id")
    fun observeAll(): Flow<List<SwingDebtRepaymentEntity>>

    @Insert
    suspend fun insert(entity: SwingDebtRepaymentEntity): Long

    @Query("DELETE FROM swing_debt_repayment WHERE id = :id")
    suspend fun delete(id: Long)
}
