package com.example.stock.core.data.hedge

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * v31 → v32（負債年利率可以填到三位小數，2026-12-22）：
 * debt_record、loan_rate_change 的 annualRateBp（bp，2.4% → 240）改成 annualRatePpm（ppm，2.4% → 24000）。
 * SQLite 舊版不能改欄位名，所以兩張表都重建：建新表、舊值 × 100 搬過去、刪舊表、新表改名。id 不變。
 */
object HedgeMigration31To32 : Migration(31, 32) {

    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `debt_record_new` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`type` TEXT NOT NULL, " +
                "`name` TEXT NOT NULL, " +
                "`principal` INTEGER NOT NULL, " +
                "`annualRatePpm` INTEGER NOT NULL, " +
                "`startDate` TEXT NOT NULL, " +
                "`termMonths` INTEGER, " +
                "`monthlyPayment` INTEGER, " +
                "`pledgedSymbol` TEXT, " +
                "`pledgedShares` INTEGER, " +
                "`note` TEXT NOT NULL)"
        )
        db.execSQL(
            "INSERT INTO `debt_record_new` (`id`, `type`, `name`, `principal`, `annualRatePpm`, `startDate`, " +
                "`termMonths`, `monthlyPayment`, `pledgedSymbol`, `pledgedShares`, `note`) " +
                "SELECT `id`, `type`, `name`, `principal`, `annualRateBp` * 100, `startDate`, " +
                "`termMonths`, `monthlyPayment`, `pledgedSymbol`, `pledgedShares`, `note` FROM `debt_record`"
        )
        db.execSQL("DROP TABLE `debt_record`")
        db.execSQL("ALTER TABLE `debt_record_new` RENAME TO `debt_record`")

        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `loan_rate_change_new` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`debtId` INTEGER NOT NULL, " +
                "`effectiveDate` TEXT NOT NULL, " +
                "`annualRatePpm` INTEGER NOT NULL, " +
                "`monthlyPayment` INTEGER)"
        )
        db.execSQL(
            "INSERT INTO `loan_rate_change_new` (`id`, `debtId`, `effectiveDate`, `annualRatePpm`, `monthlyPayment`) " +
                "SELECT `id`, `debtId`, `effectiveDate`, `annualRateBp` * 100, `monthlyPayment` FROM `loan_rate_change`"
        )
        db.execSQL("DROP TABLE `loan_rate_change`")
        db.execSQL("ALTER TABLE `loan_rate_change_new` RENAME TO `loan_rate_change`")
    }
}
