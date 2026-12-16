package com.example.stock.core.data.hedge

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * v21 → v22（可花／撥捐款連動期貨出金，2026-12-16）：option_income_transfer 加 futuresTransferId（可為 null）。
 */
object HedgeMigration21To22 : Migration(21, 22) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `option_income_transfer` ADD COLUMN `futuresTransferId` INTEGER")
    }
}
