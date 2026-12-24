package com.example.stock.core.data.hedge

import com.example.stock.dataBase.SchemaSqliteDatabase
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/** v39 → v40（虧損準備歸零，2026-12-24）：多一張空表，不會自己歸零，收租的資料都不變 */
class HedgeMigration39To40Test {

    // 23.json ~ 39.json 還不在 repo：用 22.json 建表，再跑 22 → 23 → … → 39
    private val database = SchemaSqliteDatabase("com.example.stock.core.data.hedge.HedgeDatabase/22.json")

    @Before
    fun setUp() {
        listOf(
            HedgeMigration22To23, HedgeMigration23To24, HedgeMigration24To25, HedgeMigration25To26,
            HedgeMigration26To27, HedgeMigration27To28, HedgeMigration28To29, HedgeMigration29To30,
            HedgeMigration30To31, HedgeMigration31To32, HedgeMigration32To33, HedgeMigration33To34,
            HedgeMigration34To35, HedgeMigration35To36, HedgeMigration36To37, HedgeMigration37To38,
            HedgeMigration38To39
        ).forEach { it.migrate(database.db) }
    }

    @After
    fun tearDown() = database.close()

    @Test
    fun `多一張空的歸零紀錄表 可花買回紀錄不變`() {
        database.exec("INSERT INTO option_income_transfer (date, kind, amount, note) VALUES ('2026-12-20', 'SPEND', 1000, '')")
        val query = "SELECT * FROM option_income_transfer"
        val before = database.rows(query)

        HedgeMigration39To40.migrate(database.db)

        assertEquals(before, database.rows(query))
        assertEquals(listOf("0"), database.rows("SELECT COUNT(*) FROM option_reserve_clear"))
        database.exec("INSERT INTO option_reserve_clear (date, amount) VALUES ('2026-12-24', 4230)")
        assertEquals(listOf("1|2026-12-24|4230"), database.rows("SELECT id, date, amount FROM option_reserve_clear"))
    }
}
