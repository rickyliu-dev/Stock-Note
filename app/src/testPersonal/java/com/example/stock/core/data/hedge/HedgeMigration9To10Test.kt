package com.example.stock.core.data.hedge

import com.example.stock.dataBase.SchemaSqliteDatabase
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test

class HedgeMigration9To10Test {

    private val database = SchemaSqliteDatabase("com.example.stock.core.data.hedge.HedgeDatabase/9.json")

    @After
    fun tearDown() = database.close()

    private fun migrate() = HedgeMigration9To10.migrate(database.db)

    private fun insertConfig(accountId: Long, symbol: String, include: Boolean, weightTimes100: Int) =
        database.exec(
            "INSERT INTO hedge_symbol_config (accountId, symbol, includeInExposure, weightTimes100) " +
                "VALUES ($accountId, '$symbol', ${if (include) 1 else 0}, $weightTimes100)"
        )

    /** accountId|symbol|includeInExposure|weightTimes100 */
    private fun configs() = database.rows(
        "SELECT accountId, symbol, includeInExposure, weightTimes100 FROM hedge_symbol_config ORDER BY accountId, symbol"
    )

    @Test
    fun `只有帶後綴的設定改成純代號，勾選與權重保留`() {
        insertConfig(1, "0050.TW", include = true, weightTimes100 = 150)
        insertConfig(1, "6488.TWO", include = false, weightTimes100 = 50)

        migrate()

        assertEquals(listOf("1|0050|1|150", "1|6488|0|50"), configs())
    }

    @Test
    fun `帶後綴與純代號並存時保留純代號那筆的勾選與權重`() {
        insertConfig(1, "0050.TW", include = false, weightTimes100 = 50)
        insertConfig(1, "0050", include = true, weightTimes100 = 120)

        migrate()

        assertEquals(listOf("1|0050|1|120"), configs())
    }

    @Test
    fun `帳戶裡有純代號時，其他帶後綴的設定不會被刪`() {
        insertConfig(1, "0050.TW", include = true, weightTimes100 = 100)
        insertConfig(1, "2330.TW", include = true, weightTimes100 = 80)
        insertConfig(1, "2317", include = true, weightTimes100 = 100)
        insertConfig(1, "AAPL", include = false, weightTimes100 = 100)

        migrate()

        assertEquals(
            listOf("1|0050|1|100", "1|2317|1|100", "1|2330|1|80", "1|AAPL|0|100"),
            configs()
        )
    }

    @Test
    fun `TW 與 TWO 並存、沒有純代號時不丟例外，兩筆都留著等避險頁詢問`() {
        insertConfig(1, "1234.TW", include = true, weightTimes100 = 100)
        insertConfig(1, "1234.TWO", include = false, weightTimes100 = 50)
        insertConfig(1, "0050.TW", include = true, weightTimes100 = 100)

        migrate()

        assertEquals(listOf("1|0050|1|100", "1|1234.TW|1|100", "1|1234.TWO|0|50"), configs())
    }

    @Test
    fun `不同帳戶的同一檔各自轉換，不算衝突`() {
        insertConfig(1, "1234.TW", include = true, weightTimes100 = 100)
        insertConfig(2, "1234.TWO", include = false, weightTimes100 = 50)
        insertConfig(2, "0050", include = true, weightTimes100 = 100)

        migrate()

        assertEquals(listOf("1|1234|1|100", "2|0050|1|100", "2|1234|0|50"), configs())
    }

    @Test
    fun `美股與加密貨幣代號不動`() {
        insertConfig(1, "AAPL", include = true, weightTimes100 = 100)
        insertConfig(1, "BTC-USD", include = false, weightTimes100 = 100)

        migrate()

        assertEquals(listOf("1|AAPL|1|100", "1|BTC-USD|0|100"), configs())
    }

    @Test
    fun `避險規則的賣出與買進標的、契約的 proxy 代號一併轉換`() {
        database.exec("INSERT INTO hedge_rules (id, sellSymbol, defaultBuySymbol) VALUES (1, '00685L.TW', '0050.TW')")
        database.exec(
            "INSERT INTO futures_contract_spec (code, displayName, multiplier, originalMarginPerLot, proxySymbol) " +
                "VALUES ('SRF', '小型臺灣50', 100, 50000, '0050.TW'), ('TMF', '微型臺指', 10, 20000, NULL)"
        )

        migrate()

        assertEquals(listOf("00685L|0050"), database.rows("SELECT sellSymbol, defaultBuySymbol FROM hedge_rules"))
        assertEquals(
            listOf("SRF|0050", "TMF|null"),
            database.rows("SELECT code, proxySymbol FROM futures_contract_spec ORDER BY code")
        )
    }

    @Test
    fun `空表遷移不出錯`() {
        migrate()

        assertEquals(emptyList<String>(), configs())
    }
}
