package com.example.stock.core.data.hedge

import com.example.stock.dataBase.SchemaSqliteDatabase
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/** v27 → v28（估算維持率不重複算收租）：margin_record 加 openSpreadIdsAtRecord，舊紀錄是 null */
class HedgeMigration27To28Test {

    // 23.json ~ 27.json 還不在 repo：用 22.json 建表，再跑 22 → 23 → … → 27
    private val database = SchemaSqliteDatabase("com.example.stock.core.data.hedge.HedgeDatabase/22.json")

    @Before
    fun setUp() {
        HedgeMigration22To23.migrate(database.db)
        HedgeMigration23To24.migrate(database.db)
        HedgeMigration24To25.migrate(database.db)
        HedgeMigration25To26.migrate(database.db)
        HedgeMigration26To27.migrate(database.db)
    }

    @After
    fun tearDown() = database.close()

    @Test
    fun `舊紀錄保留原本的值 新欄位是 null`() {
        database.exec(
            "INSERT INTO margin_record (id, date, equity, originalMarginTotal, note, futuresPnlAtRecord, netTransfersAtRecord) " +
                "VALUES (1, '2026-12-17', 90000, 30000, '', 5000, 0)"
        )

        HedgeMigration27To28.migrate(database.db)

        assertEquals(
            listOf("1|90000|30000|5000|0|null"),
            database.rows(
                "SELECT id, equity, originalMarginTotal, futuresPnlAtRecord, netTransfersAtRecord, openSpreadIdsAtRecord FROM margin_record"
            )
        )
    }

    @Test
    fun `升級後可以存開著的價差 id`() {
        HedgeMigration27To28.migrate(database.db)

        database.exec(
            "INSERT INTO margin_record (date, equity, originalMarginTotal, note, openSpreadIdsAtRecord) " +
                "VALUES ('2026-12-18', 90000, 30000, '', '3,5')"
        )
        assertEquals(listOf("3,5"), database.rows("SELECT openSpreadIdsAtRecord FROM margin_record"))
    }
}
