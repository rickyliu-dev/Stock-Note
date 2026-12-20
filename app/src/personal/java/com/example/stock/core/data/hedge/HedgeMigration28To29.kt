package com.example.stock.core.data.hedge

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * v28 → v29（貸款利率調整，2026-12-20）：新增 loan_rate_change（貸款的利率調整，一次一列）。
 * 舊貸款沒有調整紀錄：debt_record 的年利率就是撥款時到現在的利率，計算不變。不動舊資料。
 */
object HedgeMigration28To29 : Migration(28, 29) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `loan_rate_change` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`debtId` INTEGER NOT NULL, " +
                "`effectiveDate` TEXT NOT NULL, " +
                "`annualRateBp` INTEGER NOT NULL, " +
                "`monthlyPayment` INTEGER)"
        )
    }
}
