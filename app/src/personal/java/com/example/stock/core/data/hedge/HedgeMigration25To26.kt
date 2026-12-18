package com.example.stock.core.data.hedge

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * v25 → v26（質押和貸款，2026-12-18）：
 * - 新增 debt_record（質押、貸款各一列）
 * - total_asset_snapshot 加 debt（INTEGER，可為 null）：舊的點是 null，畫面用負債紀錄推回那天的數字
 * 不動舊資料。
 */
object HedgeMigration25To26 : Migration(25, 26) {

    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `debt_record` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`type` TEXT NOT NULL, " +
                "`name` TEXT NOT NULL, " +
                "`principal` INTEGER NOT NULL, " +
                "`annualRateBp` INTEGER NOT NULL, " +
                "`startDate` TEXT NOT NULL, " +
                "`termMonths` INTEGER, " +
                "`monthlyPayment` INTEGER, " +
                "`pledgedSymbol` TEXT, " +
                "`pledgedShares` INTEGER, " +
                "`note` TEXT NOT NULL)"
        )
        db.execSQL("ALTER TABLE `total_asset_snapshot` ADD COLUMN `debt` INTEGER")
    }
}
