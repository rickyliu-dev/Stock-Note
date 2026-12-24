package com.example.stock.core.data.hedge

import com.example.stock.dataBase.SchemaSqliteDatabase
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/** v38 → v39（其他資產「這是現金」，2026-12-24）：v38 已經加的項目和金額都不變，預設沒勾 */
class HedgeMigration38To39Test {

    // 23.json ~ 38.json 還不在 repo：用 22.json 建表，再跑 22 → 23 → … → 38
    private val database = SchemaSqliteDatabase("com.example.stock.core.data.hedge.HedgeDatabase/22.json")

    @Before
    fun setUp() {
        listOf(
            HedgeMigration22To23, HedgeMigration23To24, HedgeMigration24To25, HedgeMigration25To26,
            HedgeMigration26To27, HedgeMigration27To28, HedgeMigration28To29, HedgeMigration29To30,
            HedgeMigration30To31, HedgeMigration31To32, HedgeMigration32To33, HedgeMigration33To34,
            HedgeMigration34To35, HedgeMigration35To36, HedgeMigration36To37, HedgeMigration37To38
        ).forEach { it.migrate(database.db) }
    }

    @After
    fun tearDown() = database.close()

    @Test
    fun `已經有的項目沒勾，名稱、日期和金額都不變`() {
        database.exec(
            "INSERT INTO other_asset (name, createdOn, endDate) VALUES " +
                "('生活費', '2026-12-24', NULL), ('舊的', '2026-12-24', '2026-12-25')"
        )
        database.exec("INSERT INTO other_asset_value (assetId, date, amount) VALUES (1, '2026-12-18', 100), (2, '2026-12-18', 5)")
        val queries = listOf(
            "SELECT id, name, createdOn, endDate FROM other_asset ORDER BY id",
            "SELECT * FROM other_asset_value ORDER BY assetId"
        )
        val before = queries.map(database::rows)

        HedgeMigration38To39.migrate(database.db)

        assertEquals(before, queries.map(database::rows))
        assertEquals(listOf("1|0", "2|0"), database.rows("SELECT id, isCash FROM other_asset ORDER BY id"))
        database.exec("UPDATE other_asset SET isCash = 1 WHERE id = 1")
        assertEquals(listOf("1"), database.rows("SELECT id FROM other_asset WHERE isCash = 1"))
    }
}
