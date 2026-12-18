package com.example.stock.core.data.model

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow
import kotlinx.datetime.minus

@Dao
interface AssetSnapshotDao {
    @Upsert
    suspend fun upsert(snapshot: AssetSnapshotEntity)

    /** 補缺日用：已經有那天的快照就略過，回傳 -1（卡 A3） */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(snapshot: AssetSnapshotEntity): Long

    @Query("SELECT date FROM asset_snapshots WHERE accountId = :accountId")
    suspend fun datesByAccount(accountId: Long): List<String>

    @Query("SELECT * FROM asset_snapshots WHERE accountId = :accountId ORDER BY date ASC")
    fun snapshotsByAccount(accountId: Long): Flow<List<AssetSnapshotEntity>>

    @Query("DELETE FROM asset_snapshots WHERE accountId = :accountId")
    suspend fun deleteByAccount(accountId: Long)

    /** date 存 ISO 字串（yyyy-MM-dd），字串比較就是日期先後 */
    @Query("DELETE FROM asset_snapshots WHERE accountId = :accountId AND date >= :fromDate AND date < :beforeDate")
    suspend fun deleteRange(accountId: Long, fromDate: String, beforeDate: String)
}
