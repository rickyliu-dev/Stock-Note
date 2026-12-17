package com.example.stock.core.data.hedge

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * v23 → v24（空單比例預設組，2026-12-17）：
 * - 新增 hedge_ratio_preset（id 自動產生、name、lowerBandBp、targetBp、upperBandBp）
 * - hedge_rules 加 selectedRatioPresetId（INTEGER，可為 null）
 * - 現在的三個比例變成第一組「平常」並選中它，升級後計算完全不變。
 *   還沒改過規則（沒有資料列）時先補一列預設值；欄位預設值和 HedgeRules 的預設值相同，所以讀到的數字一樣。
 */
object HedgeMigration23To24 : Migration(23, 24) {

    const val FIRST_PRESET_NAME = "平常"

    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `hedge_ratio_preset` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`name` TEXT NOT NULL, " +
                "`lowerBandBp` INTEGER NOT NULL, " +
                "`targetBp` INTEGER NOT NULL, " +
                "`upperBandBp` INTEGER NOT NULL)"
        )
        db.execSQL("ALTER TABLE `hedge_rules` ADD COLUMN `selectedRatioPresetId` INTEGER")
        db.execSQL("INSERT OR IGNORE INTO `hedge_rules` (`id`) VALUES (1)")
        db.execSQL(
            "INSERT INTO `hedge_ratio_preset` (`id`, `name`, `lowerBandBp`, `targetBp`, `upperBandBp`) " +
                "SELECT 1, '$FIRST_PRESET_NAME', `lowerBandBp`, `targetBp`, `upperBandBp` FROM `hedge_rules` WHERE `id` = 1"
        )
        db.execSQL("UPDATE `hedge_rules` SET `selectedRatioPresetId` = 1 WHERE `id` = 1")
    }
}
