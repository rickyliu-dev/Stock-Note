package com.example.stock.core.data.hedge

import com.example.stock.dataBase.SchemaSqliteDatabase
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/** v30 → v31（手動補整體資產紀錄，2026-12-22）：新增 total_asset_manual，舊資料不動 */
class HedgeMigration30To31Test {

    // 23.json ~ 30.json 還不在 repo：用 22.json 建表，再跑 22 → 23 → … → 30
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
    }

    @After
    fun tearDown() = database.close()

    @Test
    fun `新表是空的，自動紀錄不動`() {
        database.exec(
            "INSERT INTO total_asset_snapshot (date, futuresEquity, cash, stockValue, hasFuturesEquity, debt) " +
                "VALUES ('2026-12-20', 100, 200, 300, 1, 50)"
        )
        val before = database.rows("SELECT * FROM total_asset_snapshot")

        HedgeMigration30To31.migrate(database.db)

        assertEquals(listOf("0"), database.rows("SELECT COUNT(*) FROM total_asset_manual"))
        assertEquals(before, database.rows("SELECT * FROM total_asset_snapshot"))
    }

    @Test
    fun `一天一筆，同一天再存就覆蓋`() {
        HedgeMigration30To31.migrate(database.db)

        database.exec("INSERT OR REPLACE INTO total_asset_manual (date, total, debt) VALUES ('2026-11-28', 1000000, 300000)")
        database.exec("INSERT OR REPLACE INTO total_asset_manual (date, total, debt) VALUES ('2026-11-28', 1200000, 300000)")
        database.exec("INSERT OR REPLACE INTO total_asset_manual (date, total, debt) VALUES ('2026-10-31', 900000, 310000)")

        assertEquals(
            listOf("2026-10-31|900000|310000", "2026-11-28|1200000|300000"),
            database.rows("SELECT date, total, debt FROM total_asset_manual ORDER BY date")
        )
    }
}
