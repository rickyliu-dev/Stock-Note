package com.example.stock.core.data.hedge

import com.example.stock.dataBase.SchemaSqliteDatabase
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/** v28 → v29（貸款利率調整）：新增 loan_rate_change，舊貸款不動 */
class HedgeMigration28To29Test {

    // 23.json ~ 28.json 還不在 repo：用 22.json 建表，再跑 22 → 23 → … → 28
    private val database = SchemaSqliteDatabase("com.example.stock.core.data.hedge.HedgeDatabase/22.json")

    @Before
    fun setUp() {
        HedgeMigration22To23.migrate(database.db)
        HedgeMigration23To24.migrate(database.db)
        HedgeMigration24To25.migrate(database.db)
        HedgeMigration25To26.migrate(database.db)
        HedgeMigration26To27.migrate(database.db)
        HedgeMigration27To28.migrate(database.db)
    }

    @After
    fun tearDown() = database.close()

    @Test
    fun `舊貸款保留，利率調整是空的，之後可以存調整`() {
        database.exec(
            "INSERT INTO debt_record (id, type, name, principal, annualRateBp, startDate, termMonths, monthlyPayment, " +
                "pledgedSymbol, pledgedShares, note) VALUES (1, 'LOAN', '學貸', 147117, 78, '2025-04-30', 84, 2878, NULL, NULL, '')"
        )

        HedgeMigration28To29.migrate(database.db)

        assertEquals(listOf("1|學貸|78"), database.rows("SELECT id, name, annualRateBp FROM debt_record"))
        assertEquals(emptyList<String>(), database.rows("SELECT * FROM loan_rate_change"))

        database.exec(
            "INSERT INTO loan_rate_change (debtId, effectiveDate, annualRateBp, monthlyPayment) VALUES (1, '2027-01-01', 90, NULL)"
        )
        assertEquals(
            listOf("1|1|2027-01-01|90|null"),
            database.rows("SELECT id, debtId, effectiveDate, annualRateBp, monthlyPayment FROM loan_rate_change")
        )
    }
}
