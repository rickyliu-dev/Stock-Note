package com.example.stock.core.data.hedge

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * v40 → v41（質押每日計息，2026-12-24）：新增 pledge_principal_change（還款、再借的紀錄），升級後是空表。
 * 質押的利率調整、未付利息校正和貸款共用 loan_rate_change、loan_balance_correction，不用改表；舊資料都不動。
 */
object HedgeMigration40To41 : Migration(40, 41) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `pledge_principal_change` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `debtId` INTEGER NOT NULL, " +
                "`date` TEXT NOT NULL, `before` INTEGER NOT NULL)"
        )
    }
}
