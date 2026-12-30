package com.example.stock.core.data.hedge

import com.example.stock.core.domain.hedge.model.OptionExpiryKind
import com.example.stock.core.domain.hedge.model.OptionRentConfig
import com.example.stock.dataBase.SchemaSqliteDatabase
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/** v43 → v44（最大獲利扣手續費和稅）：只加欄位，舊紀錄和舊設定都不變；數字都是編的 */
class HedgeMigration43To44Test {

    // 23.json 以後的還不在 repo：用 22.json 建表，再跑有動到這兩張表的 35 → 36
    private val database = SchemaSqliteDatabase("com.example.stock.core.data.hedge.HedgeDatabase/22.json")

    @Before
    fun setUp() = HedgeMigration35To36.migrate(database.db)

    @After
    fun tearDown() = database.close()

    @Test
    fun `舊紀錄照留 新欄位是 null`() {
        database.exec(
            "INSERT INTO option_spread (id, openDate, type, sellStrike, buyStrike, sets, premiumTimes100, closeDate, realizedPnl, " +
                "takeProfitDate, takeProfitAmount, note, expiryDate) VALUES " +
                "(1, '2026-12-01', 'CALL', 48500, 48550, 1, 1200, '2026-12-09', 550, NULL, NULL, '備註', '2026-12-09'), " +
                "(2, '2026-12-28', 'CALL', 40300, 40400, 1, 1500, NULL, NULL, NULL, NULL, '', '2027-01-04')"
        )
        val old = "SELECT id, openDate, type, sellStrike, buyStrike, sets, premiumTimes100, closeDate, realizedPnl, takeProfitDate, " +
            "takeProfitAmount, note, expiryDate, takeProfitSpendBp, rentKeepBp, rentBuyBackBp, reserveSpendBp FROM option_spread ORDER BY id"
        val before = database.rows(old)

        HedgeMigration43To44.migrate(database.db)

        assertEquals(before, database.rows(old))
        assertEquals(
            listOf("null|null|null|null", "null|null|null|null"),
            database.rows("SELECT sellPremiumTimes100, buyPremiumTimes100, expiryKind, feePerLot FROM option_spread ORDER BY id")
        )
    }

    @Test
    fun `改過的設定保留 手續費補上和程式一樣的預設值`() {
        database.exec(
            "INSERT INTO option_rent_config (id, pointValue, strikeDistanceBp, lossShareBp, takeProfitMultipleTimes100, takeProfitSpendBp, " +
                "rentKeepBp, rentBuyBackBp, donationYearlyTarget, strikeIntervalPoints, donationStartYear) " +
                "VALUES (1, 50, 150, 3333, 200, 0, 0, 6000, 3600, 100, 2027)"
        )

        HedgeMigration43To44.migrate(database.db)

        assertEquals(
            listOf("150|0|0|6000|100|2027"),
            database.rows("SELECT strikeDistanceBp, takeProfitSpendBp, rentKeepBp, rentBuyBackBp, strikeIntervalPoints, donationStartYear FROM option_rent_config")
        )
        val defaults = OptionExpiryKind.entries.joinToString("|") { OptionRentConfig.DEFAULT.feePerLot(it).toString() }
        assertEquals(listOf(defaults), database.rows("SELECT feeWednesday, feeFriday, feeMonthly FROM option_rent_config"))
    }
}
