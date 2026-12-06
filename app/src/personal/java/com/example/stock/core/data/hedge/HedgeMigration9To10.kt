package com.example.stock.core.data.hedge

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.stock.dataBase.TwSuffixSql

/**
 * v9 → v10（雜項 13）：只改資料、不改欄位。台股代號去掉 .TW／.TWO 後綴，和核心 StockDatabase v29 同步。
 * - hedge_symbol_config（主鍵 accountId＋symbol）：同一帳戶兩種寫法都有時，保留純代號那筆的勾選與權重、刪掉帶後綴的。
 * - hedge_rules 的 sellSymbol、defaultBuySymbol，futures_contract_spec 的 proxySymbol：一併轉換。
 */
object HedgeMigration9To10 : Migration(9, 10) {
    override fun migrate(db: SupportSQLiteDatabase) {
        val suffixed = TwSuffixSql.isSuffixed("symbol")
        val stripped = TwSuffixSql.stripped("symbol")

        db.execSQL(
            "DELETE FROM hedge_symbol_config WHERE $suffixed AND EXISTS (" +
                "SELECT 1 FROM hedge_symbol_config AS plain " +
                "WHERE plain.accountId = hedge_symbol_config.accountId AND plain.symbol = $stripped)"
        )
        db.execSQL("UPDATE hedge_symbol_config SET symbol = $stripped WHERE $suffixed")

        for (column in listOf("sellSymbol", "defaultBuySymbol")) {
            db.execSQL(
                "UPDATE hedge_rules SET $column = ${TwSuffixSql.stripped(column)} WHERE ${TwSuffixSql.isSuffixed(column)}"
            )
        }
        db.execSQL(
            "UPDATE futures_contract_spec SET proxySymbol = ${TwSuffixSql.stripped("proxySymbol")} " +
                "WHERE ${TwSuffixSql.isSuffixed("proxySymbol")}"
        )
    }
}
