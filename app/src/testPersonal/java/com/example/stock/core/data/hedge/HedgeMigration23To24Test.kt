package com.example.stock.core.data.hedge

import com.example.stock.dataBase.SchemaSqliteDatabase
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/** v23 → v24（空單比例預設組）：現在的三個比例變成第一組「平常」並選中它 */
class HedgeMigration23To24Test {

    // 23.json 要在第一次編譯 v23 後才有；先用 22.json 建表再跑 22 → 23
    private val database = SchemaSqliteDatabase("com.example.stock.core.data.hedge.HedgeDatabase/22.json")

    @Before
    fun setUp() = HedgeMigration22To23.migrate(database.db)

    @After
    fun tearDown() = database.close()

    private fun migrate() = HedgeMigration23To24.migrate(database.db)

    private fun presets() = database.rows(
        "SELECT id, name, lowerBandBp, targetBp, upperBandBp FROM hedge_ratio_preset ORDER BY id"
    )

    private fun rules() = database.rows(
        "SELECT lowerBandBp, targetBp, upperBandBp, shortProfitRewardPct, selectedRatioPresetId FROM hedge_rules"
    )

    @Test
    fun `改過的比例變成第一組並選中，其他規則不變`() {
        database.exec(
            "INSERT INTO hedge_rules (id, lowerBandBp, upperBandBp, targetBp, shortProfitRewardPct) VALUES (1, 2000, 3000, 2600, 15)"
        )

        migrate()

        assertEquals(listOf("1|平常|2000|2600|3000"), presets())
        assertEquals(listOf("2000|2600|3000|15|1"), rules())
    }

    @Test
    fun `沒改過規則時補一列預設值，第一組是預設比例`() {
        migrate()

        assertEquals(listOf("1|平常|2500|3000|3500"), presets())
        assertEquals(listOf("2500|3000|3500|10|1"), rules())
    }

    @Test
    fun `之後新增的組 id 從 2 開始`() {
        migrate()

        database.exec("INSERT INTO hedge_ratio_preset (name, lowerBandBp, targetBp, upperBandBp) VALUES ('跌多', 3500, 4000, 4500)")

        assertEquals(listOf("1|平常|2500|3000|3500", "2|跌多|3500|4000|4500"), presets())
    }
}
