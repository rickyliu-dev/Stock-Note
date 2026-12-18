package com.example.stock.core.data.hedge

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * v26 → v27（出金門檻預設組，2026-12-18）：
 * - 新增 hedge_withdraw_preset（id 自動產生、name、maintenanceFloorPct、maintenanceBasePct、withdrawTriggerPct）
 * - hedge_rules 加 selectedWithdrawPresetId（INTEGER，可為 null）
 * - 現在的維持率下限、基準、出金門檻變成第一組「平常」並選中它，升級後計算完全不變。
 *   沒有資料列時（例如按過恢復預設）先補一列預設值；欄位預設值和 HedgeRules 的預設值相同，所以讀到的數字一樣。
 */
object HedgeMigration26To27 : Migration(26, 27) {

    const val FIRST_PRESET_NAME = "平常"

    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `hedge_withdraw_preset` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`name` TEXT NOT NULL, " +
                "`maintenanceFloorPct` INTEGER NOT NULL, " +
                "`maintenanceBasePct` INTEGER NOT NULL, " +
                "`withdrawTriggerPct` INTEGER NOT NULL)"
        )
        db.execSQL("ALTER TABLE `hedge_rules` ADD COLUMN `selectedWithdrawPresetId` INTEGER")
        db.execSQL("INSERT OR IGNORE INTO `hedge_rules` (`id`) VALUES (1)")
        db.execSQL(
            "INSERT INTO `hedge_withdraw_preset` (`id`, `name`, `maintenanceFloorPct`, `maintenanceBasePct`, `withdrawTriggerPct`) " +
                "SELECT 1, '$FIRST_PRESET_NAME', `maintenanceFloorPct`, `maintenanceBasePct`, `withdrawTriggerPct` FROM `hedge_rules` WHERE `id` = 1"
        )
        db.execSQL("UPDATE `hedge_rules` SET `selectedWithdrawPresetId` = 1 WHERE `id` = 1")
    }
}
