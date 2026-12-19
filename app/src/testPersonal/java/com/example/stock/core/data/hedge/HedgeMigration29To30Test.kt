package com.example.stock.core.data.hedge

import com.example.stock.dataBase.SchemaSqliteDatabase
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/** v29 → v30（避險決策紀錄，2026-12-19）：新增 hedge_decision_log，舊資料不動 */
class HedgeMigration29To30Test {

    // 23.json ~ 29.json 還不在 repo：用 22.json 建表，再跑 22 → 23 → … → 29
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
    }

    @After
    fun tearDown() = database.close()

    @Test
    fun `新表是空的，預設組和規則不動`() {
        val presetsBefore = database.rows("SELECT * FROM hedge_ratio_preset ORDER BY id")
        val rulesBefore = database.rows("SELECT * FROM hedge_rules")

        HedgeMigration29To30.migrate(database.db)

        assertEquals(listOf("0"), database.rows("SELECT COUNT(*) FROM hedge_decision_log"))
        assertEquals(presetsBefore, database.rows("SELECT * FROM hedge_ratio_preset ORDER BY id"))
        assertEquals(rulesBefore, database.rows("SELECT * FROM hedge_rules"))
    }

    @Test
    fun `可以寫入一筆，可為 null 的欄位存 null`() {
        HedgeMigration29To30.migrate(database.db)

        database.exec(
            "INSERT INTO hedge_decision_log (date, createdAtEpochMs, kind, fromPresetId, fromName, fromSummary, " +
                "toPresetId, toName, toSummary, reason, maintenancePctTimes100, hedgeRatioBp) " +
                "VALUES ('2026-12-19', 1797660000000, 'RATIO', NULL, NULL, '25%–35%（目標 30%）', 2, '跌多', " +
                "'35%–45%（目標 40%）', '', NULL, NULL)"
        )

        assertEquals(
            listOf("1|2026-12-19|RATIO|null|null|2|跌多||null|null"),
            database.rows(
                "SELECT id, date, kind, fromPresetId, fromName, toPresetId, toName, reason, maintenancePctTimes100, hedgeRatioBp " +
                    "FROM hedge_decision_log"
            )
        )
    }

    @Test
    fun `id 自動往上編`() {
        HedgeMigration29To30.migrate(database.db)
        repeat(2) {
            database.exec(
                "INSERT INTO hedge_decision_log (date, createdAtEpochMs, kind, fromSummary, toPresetId, toName, toSummary, reason) " +
                    "VALUES ('2026-12-19', 0, 'WITHDRAW', 'a', 1, '平常', 'b', '')"
            )
        }

        assertEquals(listOf("1", "2"), database.rows("SELECT id FROM hedge_decision_log ORDER BY id"))
    }
}
