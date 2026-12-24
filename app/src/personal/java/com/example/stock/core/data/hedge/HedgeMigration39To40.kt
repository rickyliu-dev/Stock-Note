package com.example.stock.core.data.hedge

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/** v39 → v40（虧損準備歸零，2026-12-24）：新增 option_reserve_clear，升級後是空表，不會自己歸零；其他表都不動。 */
object HedgeMigration39To40 : Migration(39, 40) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `option_reserve_clear` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `date` TEXT NOT NULL, `amount` INTEGER NOT NULL)"
        )
    }
}
