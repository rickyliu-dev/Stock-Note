package com.example.stock.core.data.hedge

import com.example.stock.dataBase.SchemaSqliteDatabase
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test

/** v42 → v43（股票換帳戶）：只多一張空的 stock_move，可以寫入；數字都是編的 */
class HedgeMigration42To43Test {

    // 23.json 以後的還不在 repo；這次只新增表，用 22.json 建表就能驗證其他表不變
    private val database = SchemaSqliteDatabase("com.example.stock.core.data.hedge.HedgeDatabase/22.json")

    @After
    fun tearDown() = database.close()

    @Test
    fun `升級後是空表 其他表都在 可以寫入`() {
        val tables = "SELECT name FROM sqlite_master WHERE type = 'table' AND name NOT LIKE 'sqlite_%' ORDER BY name"
        val before = database.rows(tables)

        HedgeMigration42To43.migrate(database.db)

        assertEquals((before + "stock_move").sorted(), database.rows(tables))
        assertEquals(listOf("0"), database.rows("SELECT COUNT(*) FROM stock_move"))
        database.exec(
            "INSERT INTO stock_move (date, symbol, name, sourceAccountId, targetAccountId, valueOut, valueIn, transactionIds, cashEntryIds) " +
                "VALUES ('2027-01-04', '1111', '測試', 1, 2, 13000, 13000, '2,5', '')"
        )
        assertEquals(listOf("1|2027-01-04|1111|13000|2,5|"), database.rows("SELECT id, date, symbol, valueOut, transactionIds, cashEntryIds FROM stock_move"))
    }
}
