package com.example.stock.core.data.hedge

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * v36 → v37（維持率直接算進出入金，2026-12-23）：margin_record 加 transferIdsAtRecord（TEXT，可為 null）。
 * 存輸入維持率時已經記在 App 裡的期貨出入金 id（逗號分隔），之後才記的才加減。
 * 舊紀錄是 null，改用 netTransfersAtRecord 相減，下次輸入就有了。原本的欄位都不動。
 */
object HedgeMigration36To37 : Migration(36, 37) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `margin_record` ADD COLUMN `transferIdsAtRecord` TEXT")
    }
}
