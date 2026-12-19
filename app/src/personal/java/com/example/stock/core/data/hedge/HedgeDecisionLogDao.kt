package com.example.stock.core.data.hedge

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface HedgeDecisionLogDao {

    @Query("SELECT * FROM hedge_decision_log ORDER BY createdAtEpochMs DESC, id DESC")
    fun observeAll(): Flow<List<HedgeDecisionLogEntity>>

    @Insert
    suspend fun insert(log: HedgeDecisionLogEntity): Long

    @Query("UPDATE hedge_decision_log SET reason = :reason WHERE id = :id")
    suspend fun updateReason(id: Long, reason: String)

    @Query("DELETE FROM hedge_decision_log WHERE id = :id")
    suspend fun delete(id: Long)
}
