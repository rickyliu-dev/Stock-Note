package com.example.stock.core.data.hedge

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface DebtDao {

    /** 質押在前、貸款在後，各自照開始日排 */
    @Query("SELECT * FROM debt_record ORDER BY type DESC, startDate ASC, id ASC")
    fun observeAll(): Flow<List<DebtRecordEntity>>

    @Insert
    suspend fun insert(entity: DebtRecordEntity): Long

    @Update
    suspend fun update(entity: DebtRecordEntity)

    @Query("DELETE FROM debt_record WHERE id = :id")
    suspend fun delete(id: Long)
}
