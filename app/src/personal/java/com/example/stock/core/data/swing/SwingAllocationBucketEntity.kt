package com.example.stock.core.data.swing

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * swing_allocation_bucket 表（HedgeDatabase v11，卡 41）：提領分配的項目與比例（目前設定）。
 *
 * 預設五個項目不是在遷移時寫入，而是 Repository 開始觀察前「表是空的才寫入」
 * （SwingAllocationBucketDao.insertDefaultsIfEmpty，做法同 futures_contract_spec），所以升級與全新安裝走同一條路。
 * 已結算季度的分配金額另存在 swing_settlement_allocation，改這裡不影響舊紀錄。
 */
@Entity(tableName = "swing_allocation_bucket")
data class SwingAllocationBucketEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val name: String,
    val ratioBp: Long,
    val sortOrder: Int
)
