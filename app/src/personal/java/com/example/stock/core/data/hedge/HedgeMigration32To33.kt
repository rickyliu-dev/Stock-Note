package com.example.stock.core.data.hedge

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * v32 → v33（貸款剩餘本金校正，2026-12-22）：新增 loan_balance_correction（銀行顯示的剩餘本金，一次一列）。
 * 舊貸款沒有校正，計算不變。不動舊資料。
 */
object HedgeMigration32To33 : Migration(32, 33) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `loan_balance_correction` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`debtId` INTEGER NOT NULL, " +
                "`date` TEXT NOT NULL, " +
                "`balance` INTEGER NOT NULL)"
        )
    }
}
