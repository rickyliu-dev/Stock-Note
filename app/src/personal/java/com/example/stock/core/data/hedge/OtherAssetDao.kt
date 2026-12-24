package com.example.stock.core.data.hedge

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/** 自己新增的其他資產（2026-12-24） */
@Dao
abstract class OtherAssetDao {

    /** 照新增順序，包含已經刪除、過去還要算的 */
    @Query("SELECT * FROM other_asset ORDER BY id ASC")
    abstract fun observeAssets(): Flow<List<OtherAssetEntity>>

    /** 由舊到新 */
    @Query("SELECT * FROM other_asset_value ORDER BY assetId ASC, date ASC")
    abstract fun observeValues(): Flow<List<OtherAssetValueEntity>>

    @Insert
    protected abstract suspend fun insertAsset(asset: OtherAssetEntity): Long

    @Upsert
    protected abstract suspend fun upsertValue(value: OtherAssetValueEntity)

    @Query("UPDATE other_asset SET name = :name, isCash = :isCash WHERE id = :id")
    protected abstract suspend fun updateAsset(id: Long, name: String, isCash: Boolean)

    @Query("UPDATE other_asset SET endDate = :endDate WHERE id = :id")
    abstract suspend fun setEndDate(id: Long, endDate: String)

    @Query("DELETE FROM other_asset WHERE id = :id")
    protected abstract suspend fun deleteAsset(id: Long)

    @Query("DELETE FROM other_asset_value WHERE assetId = :id")
    protected abstract suspend fun deleteValues(id: Long)

    @Transaction
    open suspend fun add(asset: OtherAssetEntity, startDate: String, amount: Long) {
        val id = insertAsset(asset)
        upsertValue(OtherAssetValueEntity(assetId = id, date = startDate, amount = amount))
    }

    @Transaction
    open suspend fun update(id: Long, name: String, isCash: Boolean, value: OtherAssetValueEntity?) {
        updateAsset(id, name, isCash)
        if (value != null) upsertValue(value)
    }

    @Transaction
    open suspend fun deleteWithValues(id: Long) {
        deleteValues(id)
        deleteAsset(id)
    }
}
