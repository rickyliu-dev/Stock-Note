package com.example.stock.core.data.hedge

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface TotalAssetDao {

    /** 由舊到新 */
    @Query("SELECT * FROM total_asset_snapshot ORDER BY date ASC")
    fun observeSnapshots(): Flow<List<TotalAssetSnapshotEntity>>

    @Upsert
    suspend fun upsertSnapshot(snapshot: TotalAssetSnapshotEntity)

    @Query("SELECT * FROM total_asset_config WHERE id = 1")
    fun observeConfig(): Flow<TotalAssetConfigEntity?>

    @Upsert
    suspend fun upsertConfig(config: TotalAssetConfigEntity)
}
