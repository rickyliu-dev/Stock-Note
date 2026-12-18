package com.example.stock.core.data.hedge

import com.example.stock.dataBase.SchemaSqliteDatabase
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/** v25 → v26（質押和貸款）：新增 debt_record、total_asset_snapshot 加 debt，舊資料不動 */
class HedgeMigration25To26Test {

    // 23.json ~ 25.json 還不在 repo：用 22.json 建表，再跑 22 → 23 → 24 → 25
    private val database = SchemaSqliteDatabase("com.example.stock.core.data.hedge.HedgeDatabase/22.json")

    @Before
    fun setUp() {
        HedgeMigration22To23.migrate(database.db)
        HedgeMigration23To24.migrate(database.db)
        HedgeMigration24To25.migrate(database.db)
    }

    @After
    fun tearDown() = database.close()

    @Test
    fun `舊的整體資產點留著，負債是 null`() {
        database.exec(
            "INSERT INTO total_asset_snapshot (date, futuresEquity, cash, stockValue, hasFuturesEquity) " +
                "VALUES ('2026-12-18', 100000, 50000, 300000, 1)"
        )
        HedgeMigration25To26.migrate(database.db)

        assertEquals(
            listOf("2026-12-18|100000|50000|300000|1|null"),
            database.rows("SELECT date, futuresEquity, cash, stockValue, hasFuturesEquity, debt FROM total_asset_snapshot")
        )
        database.exec(
            "INSERT OR REPLACE INTO total_asset_snapshot (date, futuresEquity, cash, stockValue, hasFuturesEquity, debt) " +
                "VALUES ('2026-12-19', 100000, 50000, 300000, 1, 760000)"
        )
        assertEquals(listOf("760000"), database.rows("SELECT debt FROM total_asset_snapshot WHERE date = '2026-12-19'"))
    }

    @Test
    fun `新增負債表，id 自動產生，選填欄位可以是 null`() {
        HedgeMigration25To26.migrate(database.db)

        database.exec(
            "INSERT INTO debt_record (type, name, principal, annualRateBp, startDate, termMonths, monthlyPayment, " +
                "pledgedSymbol, pledgedShares, note) VALUES ('PLEDGE', '元大質押', 500000, 398, '2026-11-01', NULL, NULL, '0050', 5000, '')"
        )
        database.exec(
            "INSERT INTO debt_record (type, name, principal, annualRateBp, startDate, termMonths, monthlyPayment, " +
                "pledgedSymbol, pledgedShares, note) VALUES ('LOAN', '信貸', 300000, 240, '2026-01-15', 84, NULL, NULL, NULL, '')"
        )
        assertEquals(
            listOf("1|PLEDGE|元大質押", "2|LOAN|信貸"),
            database.rows("SELECT id, type, name FROM debt_record ORDER BY id")
        )
    }

    @Test
    fun `之前的表都還在`() {
        HedgeMigration25To26.migrate(database.db)

        assertEquals(listOf("1|平常"), database.rows("SELECT id, name FROM hedge_ratio_preset"))
        assertEquals(emptyList<String>(), database.rows("SELECT * FROM total_asset_config"))
    }
}
