package com.example.stock.core.data.hedge

import com.example.stock.dataBase.SchemaSqliteDatabase
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/** v31 → v32（負債年利率三位小數）：annualRateBp 改成 annualRatePpm，舊值 × 100，id 和其他欄位不變 */
class HedgeMigration31To32Test {

    // 23.json ~ 31.json 還不在 repo：用 22.json 建表，再跑 22 → 23 → … → 31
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
    }

    @After
    fun tearDown() = database.close()

    @Test
    fun `貸款、質押和利率調整的利率乘 100，其他欄位不動`() {
        database.exec(
            "INSERT INTO debt_record (id, type, name, principal, annualRateBp, startDate, termMonths, monthlyPayment, " +
                "pledgedSymbol, pledgedShares, note) VALUES (3, 'LOAN', '學貸', 147117, 78, '2025-04-30', 84, 2878, NULL, NULL, '備註')"
        )
        database.exec(
            "INSERT INTO debt_record (id, type, name, principal, annualRateBp, startDate, termMonths, monthlyPayment, " +
                "pledgedSymbol, pledgedShares, note) VALUES (5, 'PLEDGE', '質押', 500000, 398, '2026-11-01', NULL, NULL, '0050', 5000, '')"
        )
        database.exec(
            "INSERT INTO loan_rate_change (id, debtId, effectiveDate, annualRateBp, monthlyPayment) VALUES (2, 3, '2027-01-01', 90, NULL)"
        )

        HedgeMigration31To32.migrate(database.db)

        assertEquals(
            listOf(
                "3|LOAN|學貸|147117|7800|2025-04-30|84|2878|null|null|備註",
                "5|PLEDGE|質押|500000|39800|2026-11-01|null|null|0050|5000|"
            ),
            database.rows(
                "SELECT id, type, name, principal, annualRatePpm, startDate, termMonths, monthlyPayment, " +
                    "pledgedSymbol, pledgedShares, note FROM debt_record ORDER BY id"
            )
        )
        assertEquals(
            listOf("2|3|2027-01-01|9000|null"),
            database.rows("SELECT id, debtId, effectiveDate, annualRatePpm, monthlyPayment FROM loan_rate_change")
        )
    }

    @Test
    fun `升級後新增的負債 id 接在後面，可以存三位小數的利率`() {
        database.exec(
            "INSERT INTO debt_record (id, type, name, principal, annualRateBp, startDate, termMonths, monthlyPayment, " +
                "pledgedSymbol, pledgedShares, note) VALUES (3, 'LOAN', '學貸', 147117, 78, '2025-04-30', 84, 2878, NULL, NULL, '')"
        )

        HedgeMigration31To32.migrate(database.db)

        database.exec(
            "INSERT INTO debt_record (type, name, principal, annualRatePpm, startDate, note) " +
                "VALUES ('LOAN', '信貸', 300000, 7750, '2026-12-22', '')"
        )
        assertEquals(listOf("3|7800", "4|7750"), database.rows("SELECT id, annualRatePpm FROM debt_record ORDER BY id"))
    }
}
