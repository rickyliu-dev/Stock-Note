package com.example.stock.core.data.hedge

import com.example.stock.dataBase.SchemaSqliteDatabase
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/** v33 → v34（貸款利息算法）：debt_record 加 interestMethod，舊資料都是 MONTHLY，其他欄位和 id 不變 */
class HedgeMigration33To34Test {

    // 23.json ~ 33.json 還不在 repo：用 22.json 建表，再跑 22 → 23 → … → 33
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
        HedgeMigration32To33.migrate(database.db)
    }

    @After
    fun tearDown() = database.close()

    @Test
    fun `舊負債都是每月固定，其他欄位不動`() {
        database.exec(
            "INSERT INTO debt_record (id, type, name, principal, annualRatePpm, startDate, termMonths, monthlyPayment, " +
                "pledgedSymbol, pledgedShares, note) VALUES (3, 'LOAN', '學貸', 201172, 17800, '2025-04-30', 84, 2878, NULL, NULL, '備註')"
        )

        HedgeMigration33To34.migrate(database.db)

        assertEquals(
            listOf("3|LOAN|學貸|201172|17800|2025-04-30|84|2878|null|null|備註|MONTHLY"),
            database.rows(
                "SELECT id, type, name, principal, annualRatePpm, startDate, termMonths, monthlyPayment, " +
                    "pledgedSymbol, pledgedShares, note, interestMethod FROM debt_record"
            )
        )
        database.exec(
            "INSERT INTO debt_record (type, name, principal, annualRatePpm, startDate, note, interestMethod) " +
                "VALUES ('LOAN', '信貸', 300000, 24000, '2026-12-22', '', 'ACTUAL_DAYS')"
        )
        assertEquals(listOf("3|MONTHLY", "4|ACTUAL_DAYS"), database.rows("SELECT id, interestMethod FROM debt_record ORDER BY id"))
    }
}
