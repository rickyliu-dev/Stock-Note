package com.example.stock.core.data.hedge

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * v20 → v21（捐款起始年，2026-12-15）：option_rent_config 加 donationStartYear（可為 null = 今年）。
 * 另開一版而不是改 v20：v20 已經推上分支，可能已經裝到手機。
 */
object HedgeMigration20To21 : Migration(20, 21) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `option_rent_config` ADD COLUMN `donationStartYear` INTEGER")
    }
}
