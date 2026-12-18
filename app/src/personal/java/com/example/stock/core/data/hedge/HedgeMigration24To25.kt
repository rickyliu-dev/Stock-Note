package com.example.stock.core.data.hedge

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * v24 → v25（整體資產含避險，2026-12-18）：新增兩張表，不動舊資料。
 * - total_asset_snapshot：每天一筆（date 主鍵、futuresEquity、cash、stockValue、hasFuturesEquity）
 * - total_asset_config：一列，記選了哪些帳戶（selectedAccountIds，可為 null）
 * 期貨權益不回補，所以升級後表是空的，從第一次打開起開始記。
 * 23.json、24.json 目前不在 repo 裡；手寫遷移不需要它們。
 */
object HedgeMigration24To25 : Migration(24, 25) {

    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `total_asset_snapshot` (" +
                "`date` TEXT NOT NULL, " +
                "`futuresEquity` INTEGER NOT NULL, " +
                "`cash` INTEGER NOT NULL, " +
                "`stockValue` INTEGER NOT NULL, " +
                "`hasFuturesEquity` INTEGER NOT NULL, " +
                "PRIMARY KEY(`date`))"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `total_asset_config` (" +
                "`id` INTEGER NOT NULL, " +
                "`selectedAccountIds` TEXT, " +
                "PRIMARY KEY(`id`))"
        )
    }
}
