package com.example.stock.core.data.hedge

import com.example.stock.dataBase.SchemaSqliteDatabase
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/** v24 → v25（整體資產含避險）：只新增兩張空表，舊資料不動 */
class HedgeMigration24To25Test {

    // 23.json、24.json 還不在 repo：用 22.json 建表，再跑 22 → 23 → 24
    private val database = SchemaSqliteDatabase("com.example.stock.core.data.hedge.HedgeDatabase/22.json")

    @Before
    fun setUp() {
        HedgeMigration22To23.migrate(database.db)
        HedgeMigration23To24.migrate(database.db)
    }

    @After
    fun tearDown() = database.close()

    @Test
    fun `新增每日紀錄表，同一天再存會覆蓋`() {
        HedgeMigration24To25.migrate(database.db)

        assertEquals(emptyList<String>(), database.rows("SELECT * FROM total_asset_snapshot"))
        database.exec(
            "INSERT OR REPLACE INTO total_asset_snapshot (date, futuresEquity, cash, stockValue, hasFuturesEquity) " +
                "VALUES ('2026-12-18', 100000, 50000, 300000, 1)"
        )
        database.exec(
            "INSERT OR REPLACE INTO total_asset_snapshot (date, futuresEquity, cash, stockValue, hasFuturesEquity) " +
                "VALUES ('2026-12-18', 101000, 50000, 300000, 1)"
        )
        assertEquals(
            listOf("2026-12-18|101000|50000|300000|1"),
            database.rows("SELECT date, futuresEquity, cash, stockValue, hasFuturesEquity FROM total_asset_snapshot")
        )
    }

    @Test
    fun `帳戶選擇表可以存 null（還沒選過）`() {
        HedgeMigration24To25.migrate(database.db)

        database.exec("INSERT INTO total_asset_config (id, selectedAccountIds) VALUES (1, NULL)")
        assertEquals(1, database.rows("SELECT id FROM total_asset_config WHERE selectedAccountIds IS NULL").size)
    }

    @Test
    fun `舊的預設組還在`() {
        HedgeMigration24To25.migrate(database.db)

        assertEquals(listOf("1|平常"), database.rows("SELECT id, name FROM hedge_ratio_preset"))
    }
}
