package com.example.stock.core.data.hedge

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/** v42 → v43（股票換帳戶，2026-12-30）：新增 stock_move。升級後是空表，以前移過的不補；其他表都不動。 */
object HedgeMigration42To43 : Migration(42, 43) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `stock_move` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `date` TEXT NOT NULL, " +
                "`symbol` TEXT NOT NULL, `name` TEXT NOT NULL, " +
                "`sourceAccountId` INTEGER NOT NULL, `targetAccountId` INTEGER NOT NULL, " +
                "`valueOut` INTEGER NOT NULL, `valueIn` INTEGER NOT NULL, " +
                "`transactionIds` TEXT NOT NULL, `cashEntryIds` TEXT NOT NULL)"
        )
    }
}
