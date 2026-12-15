package com.example.stock.core.data.hedge

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * v18 → v19（避險頁改版，2026-12-15）：
 * - option_spread 加 expiryDate（結算日，ISO 日期，可為 null）
 * - futures_position 加 dividendAdjustment（除息調整，元，預設 0；舊部位都當成沒遇到除息）
 * 用手寫遷移：17.json、18.json 還沒 commit，AutoMigration 需要它們才能產生。舊的價差沒有結算日，留 null，之後在修改對話框補。
 */
object HedgeMigration18To19 : Migration(18, 19) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `option_spread` ADD COLUMN `expiryDate` TEXT")
        db.execSQL("ALTER TABLE `futures_position` ADD COLUMN `dividendAdjustment` INTEGER NOT NULL DEFAULT 0")
    }
}
