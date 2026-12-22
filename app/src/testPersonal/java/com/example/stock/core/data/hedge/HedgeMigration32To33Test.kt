package com.example.stock.core.data.hedge

import com.example.stock.dataBase.SchemaSqliteDatabase
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/** v32 → v33（貸款剩餘本金校正）：新增 loan_balance_correction，舊貸款不動 */
class HedgeMigration32To33Test {

    // 23.json ~ 32.json 還不在 repo：用 22.json 建表，再跑 22 → 23 → … → 32
    private val database = SchemaSqliteDatabase("com.example.stock.core.data.hedge.HedgeDatabase/22.json")

    @Before
    fun setUp() {
        HedgeMigration22To23.migrate(database.db)
        HedgeMigration23To24.migrate(database.db)
        HedgeMigration24To25.migrate(database.db)
        HedgeMigration25To26.migrate(database.db)
        HedgeMigration26To27.migrate(database.db)
        HedgeMigration27To28.migrate(database.db)
        HedgeMigration28To29.migrate(database.db)
        HedgeMigration29To30.migrate(database.db)
        HedgeMigration30To31.migrate(database.db)
        HedgeMigration31To32.migrate(database.db)
    }

    @After
    fun tearDown() = database.close()

    @Test
    fun `舊貸款保留，校正是空的，之後可以存校正`() {
        database.exec(
            "INSERT INTO debt_record (id, type, name, principal, annualRatePpm, startDate, termMonths, monthlyPayment, " +
                "pledgedSymbol, pledgedShares, note) VALUES (3, 'LOAN', '學貸', 201172, 17800, '2025-04-30', 84, 2878, NULL, NULL, '')"
        )

        HedgeMigration32To33.migrate(database.db)

        assertEquals(listOf("3|學貸|201172"), database.rows("SELECT id, name, principal FROM debt_record"))
        assertEquals(emptyList<String>(), database.rows("SELECT * FROM loan_balance_correction"))

        database.exec("INSERT INTO loan_balance_correction (debtId, date, balance) VALUES (3, '2026-12-22', 147117)")
        assertEquals(
            listOf("1|3|2026-12-22|147117"),
            database.rows("SELECT id, debtId, date, balance FROM loan_balance_correction")
        )
    }
}
