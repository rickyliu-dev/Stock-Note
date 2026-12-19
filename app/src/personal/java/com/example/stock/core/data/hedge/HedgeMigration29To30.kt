package com.example.stock.core.data.hedge

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * v29 → v30（避險決策紀錄，2026-12-19）：新增 hedge_decision_log。不動舊資料，升級後是空表。
 * 手寫是因為 23.json ~ 29.json 還沒 commit，AutoMigration 讀不到 29.json。
 * 欄位要和 HedgeDecisionLogEntity 一模一樣（Room 開資料庫時會比對）。
 */
object HedgeMigration29To30 : Migration(29, 30) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `hedge_decision_log` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`date` TEXT NOT NULL, " +
                "`createdAtEpochMs` INTEGER NOT NULL, " +
                "`kind` TEXT NOT NULL, " +
                "`fromPresetId` INTEGER, " +
                "`fromName` TEXT, " +
                "`fromSummary` TEXT NOT NULL, " +
                "`toPresetId` INTEGER NOT NULL, " +
                "`toName` TEXT NOT NULL, " +
                "`toSummary` TEXT NOT NULL, " +
                "`reason` TEXT NOT NULL, " +
                "`maintenancePctTimes100` INTEGER, " +
                "`hedgeRatioBp` INTEGER)"
        )
    }
}
