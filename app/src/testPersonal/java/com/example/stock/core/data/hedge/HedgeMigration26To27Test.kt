package com.example.stock.core.data.hedge

import com.example.stock.dataBase.SchemaSqliteDatabase
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/** v26 → v27（出金門檻預設組）：現在的維持率下限、基準、出金門檻變成第一組「平常」並選中它 */
class HedgeMigration26To27Test {

    // 23.json ~ 26.json 還不在 repo：用 22.json 建表，再跑 22 → 23 → … → 26
    private val database = SchemaSqliteDatabase("com.example.stock.core.data.hedge.HedgeDatabase/22.json")

    @Before
    fun setUp() {
        HedgeMigration22To23.migrate(database.db)
        HedgeMigration23To24.migrate(database.db)
        HedgeMigration24To25.migrate(database.db)
        HedgeMigration25To26.migrate(database.db)
    }

    @After
    fun tearDown() = database.close()

    private fun migrate() = HedgeMigration26To27.migrate(database.db)

    private fun presets() = database.rows(
        "SELECT id, name, maintenanceFloorPct, maintenanceBasePct, withdrawTriggerPct FROM hedge_withdraw_preset ORDER BY id"
    )

    private fun rules() = database.rows(
        "SELECT maintenanceFloorPct, maintenanceBasePct, withdrawTriggerPct, targetBp, selectedRatioPresetId, selectedWithdrawPresetId FROM hedge_rules"
    )

    @Test
    fun `改過的維持率門檻變成第一組並選中，其他規則和空單比例預設組不變`() {
        database.exec(
            "UPDATE hedge_rules SET maintenanceFloorPct = 220, maintenanceBasePct = 300, withdrawTriggerPct = 350, targetBp = 2800 WHERE id = 1"
        )

        migrate()

        assertEquals(listOf("1|平常|220|300|350"), presets())
        assertEquals(listOf("220|300|350|2800|1|1"), rules())
    }

    @Test
    fun `沒有規則那一列時先補預設值，第一組就是預設的 200、300、400`() {
        database.exec("DELETE FROM hedge_rules")

        migrate()

        assertEquals(listOf("1|平常|200|300|400"), presets())
        assertEquals(listOf("200|300|400|3000|null|1"), rules())
    }

    @Test
    fun `之後新增的組 id 接著編`() {
        migrate()

        database.exec(
            "INSERT INTO hedge_withdraw_preset (name, maintenanceFloorPct, maintenanceBasePct, withdrawTriggerPct) VALUES ('跌多', 150, 200, 300)"
        )
        assertEquals(listOf("1|平常|200|300|400", "2|跌多|150|200|300"), presets())
    }
}
