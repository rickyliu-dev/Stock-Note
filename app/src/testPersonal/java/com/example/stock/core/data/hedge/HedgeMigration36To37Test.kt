package com.example.stock.core.data.hedge

import com.example.stock.dataBase.SchemaSqliteDatabase
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/** v36 → v37（維持率直接算進出入金）：margin_record 加 transferIdsAtRecord，舊紀錄是 null */
class HedgeMigration36To37Test {

    // 23.json ~ 36.json 還不在 repo：用 22.json 建表，再跑 22 → 23 → … → 36
    private val database = SchemaSqliteDatabase("com.example.stock.core.data.hedge.HedgeDatabase/22.json")

    @Before
    fun setUp() {
        listOf(
            HedgeMigration22To23, HedgeMigration23To24, HedgeMigration24To25, HedgeMigration25To26,
            HedgeMigration26To27, HedgeMigration27To28, HedgeMigration28To29, HedgeMigration29To30,
            HedgeMigration30To31, HedgeMigration31To32, HedgeMigration32To33, HedgeMigration33To34,
            HedgeMigration34To35, HedgeMigration35To36
        ).forEach { it.migrate(database.db) }
    }

    @After
    fun tearDown() = database.close()

    @Test
    fun `舊紀錄保留原本的值 新欄位是 null 之後可以存出入金 id`() {
        database.exec(
            "INSERT INTO margin_record (id, date, equity, originalMarginTotal, note, futuresPnlAtRecord, netTransfersAtRecord, " +
                "openSpreadIdsAtRecord) VALUES (1, '2026-12-23', 65387, 17400, '備註', 5000, -300, '3,5')"
        )

        HedgeMigration36To37.migrate(database.db)

        assertEquals(
            listOf("1|2026-12-23|65387|17400|備註|5000|-300|3,5|null"),
            database.rows(
                "SELECT id, date, equity, originalMarginTotal, note, futuresPnlAtRecord, netTransfersAtRecord, " +
                    "openSpreadIdsAtRecord, transferIdsAtRecord FROM margin_record"
            )
        )
        database.exec(
            "INSERT INTO margin_record (date, equity, originalMarginTotal, note, transferIdsAtRecord) " +
                "VALUES ('2026-12-24', 90000, 30000, '', '7,8')"
        )
        assertEquals(listOf("7,8"), database.rows("SELECT transferIdsAtRecord FROM margin_record WHERE date = '2026-12-24'"))
    }
}
