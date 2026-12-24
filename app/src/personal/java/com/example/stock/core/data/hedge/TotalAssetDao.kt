package com.example.stock.core.data.hedge

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.example.stock.core.domain.totalasset.DebtRecalculationDay
import kotlinx.coroutines.flow.Flow

@Dao
interface TotalAssetDao {

    /** 由舊到新 */
    @Query("SELECT * FROM total_asset_snapshot ORDER BY date ASC")
    fun observeSnapshots(): Flow<List<TotalAssetSnapshotEntity>>

    @Upsert
    suspend fun upsertSnapshot(snapshot: TotalAssetSnapshotEntity)

    /** 只改負債這一欄；存的已經不是 before 時不動 */
    @Query("UPDATE total_asset_snapshot SET debt = :after WHERE date = :date AND debt = :before")
    suspend fun updateSnapshotDebt(date: String, before: Long, after: Long)

    /** 重算負債（2026-12-24）：選的日子一次全改 */
    @Transaction
    suspend fun updateSnapshotDebts(days: List<DebtRecalculationDay>) {
        days.forEach { updateSnapshotDebt(it.date.toString(), it.before, it.after) }
    }

    /** 手動補的過去紀錄（2026-12-22），由舊到新 */
    @Query("SELECT * FROM total_asset_manual ORDER BY date ASC")
    fun observeManualEntries(): Flow<List<TotalAssetManualEntity>>

    @Upsert
    suspend fun upsertManualEntry(entry: TotalAssetManualEntity)

    @Query("DELETE FROM total_asset_manual WHERE date = :date")
    suspend fun deleteManualEntry(date: String)

    @Query("SELECT * FROM total_asset_config WHERE id = 1")
    fun observeConfig(): Flow<TotalAssetConfigEntity?>

    @Upsert
    suspend fun upsertConfig(config: TotalAssetConfigEntity)
}
