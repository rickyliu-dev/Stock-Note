package com.example.stock.core.data.hedge

import com.example.stock.dataBase.SchemaSqliteDatabase
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/** v40 → v41（質押每日計息，2026-12-24）：多一張空表，負債、利率調整、校正和公司都不變；數字都是編的 */
class HedgeMigration40To41Test {

    // 23.json ~ 40.json 還不在 repo：用 22.json 建表，再跑 22 → 23 → … → 40
    private val database = SchemaSqliteDatabase("com.example.stock.core.data.hedge.HedgeDatabase/22.json")

    @Before
    fun setUp() {
        listOf(
            HedgeMigration22To23, HedgeMigration23To24, HedgeMigration24To25, HedgeMigration25To26,
            HedgeMigration26To27, HedgeMigration27To28, HedgeMigration28To29, HedgeMigration29To30,
            HedgeMigration30To31, HedgeMigration31To32, HedgeMigration32To33, HedgeMigration33To34,
            HedgeMigration34To35, HedgeMigration35To36, HedgeMigration36To37, HedgeMigration37To38,
            HedgeMigration38To39, HedgeMigration39To40
        ).forEach { it.migrate(database.db) }
    }

    @After
    fun tearDown() = database.close()

    @Test
    fun `質押和貸款的資料都不變，多一張空的還款再借紀錄`() {
        database.exec("INSERT INTO pledge_company (id, name, ratioMode, defaultRatePpm) VALUES (1, '測試證金', 'COMBINED', 30000)")
        database.exec(
            "INSERT INTO debt_record (id, type, name, principal, annualRatePpm, startDate, pledgedSymbol, pledgedShares, note, " +
                "interestMethod, pledgeCompanyId) VALUES (2, 'PLEDGE', '測試證金', 50000, 30000, '2026-06-01', '0050', 1000, '', 'MONTHLY', 1)"
        )
        database.exec("INSERT INTO loan_rate_change (debtId, effectiveDate, annualRatePpm) VALUES (3, '2026-07-01', 12000)")
        database.exec("INSERT INTO loan_balance_correction (debtId, date, balance) VALUES (3, '2026-08-01', 80000)")
        val queries = listOf("debt_record", "pledge_company", "loan_rate_change", "loan_balance_correction").map { "SELECT * FROM $it" }
        val before = queries.map(database::rows)

        HedgeMigration40To41.migrate(database.db)

        assertEquals(before, queries.map(database::rows))
        assertEquals(listOf("0"), database.rows("SELECT COUNT(*) FROM pledge_principal_change"))
        database.exec("INSERT INTO pledge_principal_change (debtId, date, before) VALUES (2, '2026-12-24', 50000)")
        assertEquals(listOf("1|2|2026-12-24|50000"), database.rows("SELECT id, debtId, date, before FROM pledge_principal_change"))
    }
}
