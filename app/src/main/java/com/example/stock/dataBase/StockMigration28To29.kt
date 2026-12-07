package com.example.stock.dataBase

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.stock.core.data.TwSuffixSql

/**
 * v28 → v29（雜項 13）：只改資料、不改欄位。台股代號去掉 .TW／.TWO 後綴（0050.TW → 0050）。
 * - transactions.symbol：直接改。
 * - stock_prices（主鍵 symbol，只是報價快取）：兩種寫法都有時刪掉帶後綴的，其餘改名。
 *   同一檔 .TW 與 .TWO 都有、沒有純代號時（雜項 19），UPDATE OR IGNORE 只改得動其中一筆，剩下的帶後綴列刪掉；
 *   留下哪一筆不重要，下次更新報價會重抓。
 * 寫成遷移的好處：還原 v28 以前的舊備份時也會自動轉換。
 */
object StockMigration28To29 : Migration(28, 29) {
    override fun migrate(db: SupportSQLiteDatabase) {
        val suffixed = TwSuffixSql.isSuffixed("symbol")
        val stripped = TwSuffixSql.stripped("symbol")

        db.execSQL("UPDATE transactions SET symbol = $stripped WHERE $suffixed")

        db.execSQL(
            "DELETE FROM stock_prices WHERE $suffixed " +
                "AND $stripped IN (SELECT symbol FROM stock_prices)"
        )
        db.execSQL("UPDATE OR IGNORE stock_prices SET symbol = $stripped WHERE $suffixed")
        db.execSQL("DELETE FROM stock_prices WHERE $suffixed")
    }
}
