package com.example.stock.core.data.hedge

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * v30 → v31（手動補整體資產紀錄，2026-12-22）：新增 total_asset_manual。不動舊資料，升級後是空表。
 * 手寫是因為 23.json ~ 30.json 還沒 commit，AutoMigration 讀不到 30.json。
 * 欄位要和 TotalAssetManualEntity 一模一樣（Room 開資料庫時會比對）。
 */
object HedgeMigration30To31 : Migration(30, 31) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `total_asset_manual` (" +
                "`date` TEXT NOT NULL, " +
                "`total` INTEGER NOT NULL, " +
                "`debt` INTEGER NOT NULL, " +
                "PRIMARY KEY(`date`))"
        )
    }
}
