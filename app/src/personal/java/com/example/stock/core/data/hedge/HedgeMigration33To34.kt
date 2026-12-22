package com.example.stock.core.data.hedge

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * v33 → v34（貸款利息算法，2026-12-22）：debt_record 加 interestMethod（TEXT，MONTHLY／ACTUAL_DAYS）。
 * 為了不用欄位預設值（Room 比對 schema 時要和 entity 一樣），整張表重建：舊資料全部當 MONTHLY（每月固定），計算不變，id 不變。
 */
object HedgeMigration33To34 : Migration(33, 34) {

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
                "`note` TEXT NOT NULL, " +
                "`interestMethod` TEXT NOT NULL)"
        )
        db.execSQL(
            "INSERT INTO `debt_record_new` (`id`, `type`, `name`, `principal`, `annualRatePpm`, `startDate`, " +
                "`termMonths`, `monthlyPayment`, `pledgedSymbol`, `pledgedShares`, `note`, `interestMethod`) " +
                "SELECT `id`, `type`, `name`, `principal`, `annualRatePpm`, `startDate`, " +
                "`termMonths`, `monthlyPayment`, `pledgedSymbol`, `pledgedShares`, `note`, 'MONTHLY' FROM `debt_record`"
        )
        db.execSQL("DROP TABLE `debt_record`")
        db.execSQL("ALTER TABLE `debt_record_new` RENAME TO `debt_record`")
    }
}
