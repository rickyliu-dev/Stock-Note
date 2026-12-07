package com.example.stock.core.data.hedge

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.stock.core.data.TwSuffixSql

/**
 * v9 → v10（雜項 13）：只改資料、不改欄位。台股代號去掉 .TW／.TWO 後綴，和核心 StockDatabase v29 同步。
 * - hedge_symbol_config（主鍵 accountId＋symbol）：同一帳戶兩種寫法都有時，保留純代號那筆的勾選與權重、刪掉帶後綴的。
 *   同一帳戶 .TW 與 .TWO 都有、沒有純代號時（雜項 19），兩筆都不動，留給避險頁詢問要保留哪一筆。
 * - hedge_rules 的 sellSymbol、defaultBuySymbol，futures_contract_spec 的 proxySymbol：一併轉換。
 *
 * 子查詢裡同一張表出現兩次，外層那一列的欄位一定要寫表名（hedge_symbol_config.symbol）；
 * 沒寫的話會被解析成子查詢別名的欄位（雜項 19 修正的誤刪）。
 */
object HedgeMigration9To10 : Migration(9, 10) {
    private const val OUTER_SYMBOL = "hedge_symbol_config.symbol"

    override fun migrate(db: SupportSQLiteDatabase) {
        val outerSuffixed = TwSuffixSql.isSuffixed(OUTER_SYMBOL)
        val outerStripped = TwSuffixSql.stripped(OUTER_SYMBOL)

        db.execSQL(
            "DELETE FROM hedge_symbol_config WHERE $outerSuffixed AND EXISTS (" +
                "SELECT 1 FROM hedge_symbol_config AS plain " +
                "WHERE plain.accountId = hedge_symbol_config.accountId AND plain.symbol = $outerStripped)"
        )
        db.execSQL(
            "UPDATE OR IGNORE hedge_symbol_config SET symbol = $outerStripped WHERE $outerSuffixed AND NOT EXISTS (" +
                "SELECT 1 FROM hedge_symbol_config AS other " +
                "WHERE other.accountId = hedge_symbol_config.accountId AND other.symbol <> $OUTER_SYMBOL " +
                "AND ${TwSuffixSql.stripped("other.symbol")} = $outerStripped)"
        )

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
