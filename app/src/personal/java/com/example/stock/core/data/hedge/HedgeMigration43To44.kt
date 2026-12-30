package com.example.stock.core.data.hedge

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * v43 → v44（最大獲利扣掉手續費和稅，2026-12-30）。只加欄位，原本的欄位都不動。
 *
 * - option_rent_config：三種選擇權的每口手續費，已經改過設定的那一列補預設值 18／12／12。
 * - option_spread：開倉當時的兩腳點數、種類、每口手續費。舊紀錄只有相減後的點數，推不回來，
 *   全部留 null，最大獲利照舊不扣；使用者可以自己補填。
 */
object HedgeMigration43To44 : Migration(43, 44) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `option_rent_config` ADD COLUMN `feeWednesday` INTEGER NOT NULL DEFAULT 18")
        db.execSQL("ALTER TABLE `option_rent_config` ADD COLUMN `feeFriday` INTEGER NOT NULL DEFAULT 12")
        db.execSQL("ALTER TABLE `option_rent_config` ADD COLUMN `feeMonthly` INTEGER NOT NULL DEFAULT 12")
        db.execSQL("ALTER TABLE `option_spread` ADD COLUMN `sellPremiumTimes100` INTEGER")
        db.execSQL("ALTER TABLE `option_spread` ADD COLUMN `buyPremiumTimes100` INTEGER")
        db.execSQL("ALTER TABLE `option_spread` ADD COLUMN `expiryKind` TEXT")
        db.execSQL("ALTER TABLE `option_spread` ADD COLUMN `feePerLot` INTEGER")
    }
}
