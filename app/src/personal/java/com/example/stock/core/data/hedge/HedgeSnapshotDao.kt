package com.example.stock.core.data.hedge

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface HedgeSnapshotDao {

    /** 最新的在最前面 */
    @Query("SELECT * FROM hedge_snapshot ORDER BY date DESC")
    fun observeAll(): Flow<List<HedgeSnapshotEntity>>

    /** 主鍵是 date，同一天再存就覆蓋 */
    @Upsert
    suspend fun upsert(snapshot: HedgeSnapshotEntity)

    @Query("DELETE FROM hedge_snapshot WHERE date = :date")
    suspend fun deleteByDate(date: String)
}
