package com.example.stock.core.data.hedge

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * v27 → v28（估算維持率不重複算收租，2026-12-18）：margin_record 加 openSpreadIdsAtRecord（TEXT，可為 null）。
 * 存輸入維持率時還開著的收租價差 id（逗號分隔）。舊紀錄是 null，估算時改用日期推斷，下次輸入就有了。
 */
object HedgeMigration27To28 : Migration(27, 28) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `margin_record` ADD COLUMN `openSpreadIdsAtRecord` TEXT")
    }
}
