package com.example.stock.core.data.hedge

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * v38 → v39（其他資產「這是現金」，2026-12-24）：other_asset 加 isCash（0／1），已經有的項目都是 0（沒勾），原本的欄位和金額都不動。
 */
object HedgeMigration38To39 : Migration(38, 39) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `other_asset` ADD COLUMN `isCash` INTEGER NOT NULL DEFAULT 0")
    }
}
