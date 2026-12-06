package com.example.stock.dataBase

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test

class StockMigration28To29Test {

    private val database = SchemaSqliteDatabase("com.example.stock.dataBase.StockDatabase/28.json")

    @After
    fun tearDown() = database.close()

    private fun migrate() = StockMigration28To29.migrate(database.db)

    private fun insertPrice(symbol: String, price: Double) =
        database.exec("INSERT INTO stock_prices (symbol, price, change, changePercent) VALUES ('$symbol', $price, 0, 0)")

    private fun insertTransaction(symbol: String) =
        database.exec(
            "INSERT INTO transactions (accountId, type, symbol, name, price, shares, date, fee, tax, note, dividend, " +
                "total, participatingShares) VALUES (1, 'BUY', '$symbol', '', 10, 1000, '2026-01-02', 0, 0, '', 0, 0, 0)"
        )

    private fun prices() = database.rows("SELECT symbol, price FROM stock_prices ORDER BY symbol")

    @Test
    fun `交易代號去掉 TW 與 TWO 後綴，其他代號不動`() {
        listOf("0050.TW", "6488.TWO", "2330", "AAPL", "BTC-USD").forEach(::insertTransaction)

        migrate()

        assertEquals(
            listOf("0050", "2330", "6488", "AAPL", "BTC-USD"),
            database.rows("SELECT symbol FROM transactions ORDER BY symbol")
        )
    }

    @Test
    fun `報價只有帶後綴的改成純代號`() {
        insertPrice("0050.TW", 190.5)
        insertPrice("6488.TWO", 400.0)

        migrate()

        assertEquals(listOf("0050|190.5", "6488|400.0"), prices())
    }

    @Test
    fun `報價帶後綴與純代號並存時保留純代號那筆`() {
        insertPrice("0050.TW", 190.5)
        insertPrice("0050", 191.0)

        migrate()

        assertEquals(listOf("0050|191.0"), prices())
    }

    @Test
    fun `報價 TW 與 TWO 並存、沒有純代號時不丟例外，只留一筆純代號`() {
        insertPrice("1234.TW", 50.0)
        insertPrice("1234.TWO", 49.0)
        insertPrice("0050.TW", 190.5)

        migrate()

        val result = prices()
        assertEquals(listOf("0050", "1234"), result.map { it.substringBefore("|") })
        assertEquals("0050|190.5", result[0])
    }

    @Test
    fun `報價的美股與加密貨幣代號不動`() {
        insertPrice("AAPL", 230.0)
        insertPrice("BTC-USD", 90000.0)

        migrate()

        assertEquals(listOf("AAPL|230.0", "BTC-USD|90000.0"), prices())
    }

    @Test
    fun `空表遷移不出錯`() {
        migrate()

        assertEquals(emptyList<String>(), prices())
        assertEquals(emptyList<String>(), database.rows("SELECT symbol FROM transactions"))
    }
}
