package com.example.stock.core.data.swing

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * swing_config 表（HedgeDatabase v11，卡 41）：波段帳戶季結算的設定，固定只有一列（id = 1）。
 * 沒有資料列時 Repository 回傳預設值，第一次修改才寫入（做法同 hedge_rules）。
 *
 * 比例用 bp（0.01%）存成整數：5000 = 50%。
 * swingAccountId 對應核心 accounts.id（無法建外鍵）；還沒選帳戶時為 null，
 * 波段帳戶被刪除時由 SwingAccountDeletionHook 設回 null。
 */
@Entity(tableName = "swing_config")
data class SwingConfigEntity(
    @PrimaryKey
    val id: Long = SINGLE_ROW_ID,
    val swingAccountId: Long? = null,
    /** 分紅比例：溢出淨利潤 × 這個比例 */
    @ColumnInfo(defaultValue = "5000")
    val profitShareBp: Long = 5000L,
    /** 現金提領上限：季末現金 × 這個比例 */
    @ColumnInfo(defaultValue = "8000")
    val cashCapBp: Long = 8000L
) {
    companion object {
        const val SINGLE_ROW_ID = 1L
    }
}
