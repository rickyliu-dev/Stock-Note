package com.example.stock.core.data.swing

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
abstract class SwingAllocationBucketDao {

    @Query("SELECT * FROM swing_allocation_bucket ORDER BY sortOrder, id")
    abstract fun observeAll(): Flow<List<SwingAllocationBucketEntity>>

    @Query("SELECT COUNT(*) FROM swing_allocation_bucket")
    protected abstract suspend fun count(): Int

    @Insert
    protected abstract suspend fun insertAll(buckets: List<SwingAllocationBucketEntity>)

    @Query("DELETE FROM swing_allocation_bucket")
    protected abstract suspend fun deleteAll()

    /** 只在全新安裝或從 v10 升級後第一次觀察時寫入預設項目 */
    @Transaction
    open suspend fun insertDefaultsIfEmpty(defaults: List<SwingAllocationBucketEntity>) {
        if (count() == 0) insertAll(defaults)
    }

    /** 設定頁儲存：整份換掉（項目少、要能重新排序） */
    @Transaction
    open suspend fun replaceAll(buckets: List<SwingAllocationBucketEntity>) {
        deleteAll()
        insertAll(buckets)
    }
}
