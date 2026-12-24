package com.example.stock.core.data.hedge

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * v37 → v38（自己新增其他資產，2026-12-24）：
 * - 新增 other_asset、other_asset_value，升級後是空表。
 * - total_asset_manual 的 debt 改成可以是 null（重建表）：null = 沒填負債，用負債紀錄推回那天。
 *   舊的手動紀錄照抄，0 還是 0。
 *
 * total_asset_snapshot 不動，其他資產在讀的時候才加上去。
 * 欄位要和 OtherAssetEntity、OtherAssetValueEntity、TotalAssetManualEntity 一模一樣（Room 開資料庫時會比對）。
 */
object HedgeMigration37To38 : Migration(37, 38) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `other_asset` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`name` TEXT NOT NULL, " +
                "`createdOn` TEXT NOT NULL, " +
                "`endDate` TEXT)"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `other_asset_value` (" +
                "`assetId` INTEGER NOT NULL, " +
                "`date` TEXT NOT NULL, " +
                "`amount` INTEGER NOT NULL, " +
                "PRIMARY KEY(`assetId`, `date`))"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `total_asset_manual_new` (" +
                "`date` TEXT NOT NULL, " +
                "`total` INTEGER NOT NULL, " +
                "`debt` INTEGER, " +
                "PRIMARY KEY(`date`))"
        )
        db.execSQL(
            "INSERT INTO `total_asset_manual_new` (`date`, `total`, `debt`) " +
                "SELECT `date`, `total`, `debt` FROM `total_asset_manual`"
        )
        db.execSQL("DROP TABLE `total_asset_manual`")
        db.execSQL("ALTER TABLE `total_asset_manual_new` RENAME TO `total_asset_manual`")
    }
}
