package com.example.stock.core.data.hedge

import com.example.stock.dataBase.SchemaSqliteDatabase
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/** v41 → v42（波段季結算每個帳戶各自一條）：舊紀錄都標成 0（還沒確認帳戶），其他欄位一個都不變；數字都是編的 */
class HedgeMigration41To42Test {

    // 23.json ~ 41.json 還不在 repo：用 22.json 建表，再跑 22 → 23 → … → 41
    private val database = SchemaSqliteDatabase("com.example.stock.core.data.hedge.HedgeDatabase/22.json")

    @Before
    fun setUp() {
        listOf(
            HedgeMigration22To23, HedgeMigration23To24, HedgeMigration24To25, HedgeMigration25To26,
            HedgeMigration26To27, HedgeMigration27To28, HedgeMigration28To29, HedgeMigration29To30,
            HedgeMigration30To31, HedgeMigration31To32, HedgeMigration32To33, HedgeMigration33To34,
            HedgeMigration34To35, HedgeMigration35To36, HedgeMigration36To37, HedgeMigration37To38,
            HedgeMigration38To39, HedgeMigration39To40, HedgeMigration40To41
        ).forEach { it.migrate(database.db) }
    }

    @After
    fun tearDown() = database.close()

    private fun insertOldRecords() {
        database.exec("INSERT INTO swing_config (id, swingAccountId, profitShareBp, cashCapBp) VALUES (1, 2, 4000, 7000)")
        database.exec("INSERT INTO swing_settlement VALUES (2026, 3, 590000, -169306, 0, 905, 436940, 724, 5000, 8000, 10935, 11240, '2026-12-05')")
        database.exec("INSERT INTO swing_settlement VALUES (2026, 4, 437121, 800, 7852, 50000, 250000, 0, 5000, 8000, NULL, NULL, '2027-01-02')")
        database.exec("INSERT INTO swing_settlement_allocation VALUES (2026, 3, 0, '現金', 3000, 217)")
        database.exec("INSERT INTO swing_settlement_allocation VALUES (2026, 3, 1, '自由使用', 7000, 506)")
        database.exec("INSERT INTO swing_withdrawal_mark (transactionId, year, quarter) VALUES (31, 2026, 3)")
        database.exec(
            "INSERT INTO swing_debt_repayment (id, date, amount, transactionId, createdCoreWithdrawal, note) " +
                "VALUES (5, '2026-12-13', 7852, 40, 1, '備註')"
        )
    }

    private val settlementColumns = "year, quarter, startBase, newCapital, carriedDebt, endCash, endHoldings, withdrawn, " +
        "profitShareBp, cashCapBp, benchmarkStartPriceTimes100, benchmarkEndPriceTimes100, settledDate"

    private val oldColumns = listOf(
        "SELECT $settlementColumns FROM swing_settlement ORDER BY year, quarter",
        "SELECT year, quarter, sortOrder, name, ratioBp, amount FROM swing_settlement_allocation ORDER BY year, quarter, sortOrder",
        "SELECT transactionId, year, quarter FROM swing_withdrawal_mark",
        "SELECT id, date, amount, transactionId, createdCoreWithdrawal, note FROM swing_debt_repayment",
        "SELECT * FROM swing_config"
    )

    @Test
    fun `舊紀錄的數字都不變 帳戶先填 0`() {
        insertOldRecords()
        val before = oldColumns.map(database::rows)

        HedgeMigration41To42.migrate(database.db)

        assertEquals(before, oldColumns.map(database::rows))
        listOf("swing_settlement", "swing_settlement_allocation", "swing_withdrawal_mark", "swing_debt_repayment").forEach { table ->
            assertEquals(table, listOf("0"), database.rows("SELECT DISTINCT accountId FROM $table"))
        }
    }

    @Test
    fun `升級後同一季可以存兩個帳戶的結算`() {
        insertOldRecords()
        HedgeMigration41To42.migrate(database.db)

        database.exec("UPDATE swing_settlement SET accountId = 2 WHERE accountId = 0")
        database.exec(
            "INSERT INTO swing_settlement (accountId, $settlementColumns) " +
                "VALUES (9, 2026, 4, 0, 100000, 0, 100000, 0, 0, 5000, 8000, NULL, NULL, '2027-01-05')"
        )

        assertEquals(
            listOf("2|2026|3|590000", "2|2026|4|437121", "9|2026|4|0"),
            database.rows("SELECT accountId, year, quarter, startBase FROM swing_settlement ORDER BY accountId, year, quarter")
        )
    }

    @Test
    fun `沒有用過季結算的升級後都是空表`() {
        HedgeMigration41To42.migrate(database.db)

        assertEquals(listOf("0"), database.rows("SELECT COUNT(*) FROM swing_settlement"))
        assertEquals(listOf("0"), database.rows("SELECT COUNT(*) FROM swing_settlement_allocation"))
    }
}
