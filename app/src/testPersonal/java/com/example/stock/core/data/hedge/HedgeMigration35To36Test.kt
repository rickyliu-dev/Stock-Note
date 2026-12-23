package com.example.stock.core.data.hedge

import com.example.stock.core.domain.hedge.calc.ShortProfitRewardCalculator
import com.example.stock.core.domain.hedge.model.OptionSettlementRatio
import com.example.stock.core.domain.hedge.model.OptionSpread
import com.example.stock.dataBase.SchemaSqliteDatabase
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/** v35 → v36（改比例不溯及既往）：舊紀錄補上原本的比例，和現在設定的比例無關；數字都是編的 */
class HedgeMigration35To36Test {

    // 23.json ~ 35.json 還不在 repo：用 22.json 建表，再跑 22 → 23 → … → 35
    private val database = SchemaSqliteDatabase("com.example.stock.core.data.hedge.HedgeDatabase/22.json")

    @Before
    fun setUp() {
        listOf(
            HedgeMigration22To23, HedgeMigration23To24, HedgeMigration24To25, HedgeMigration25To26,
            HedgeMigration26To27, HedgeMigration27To28, HedgeMigration28To29, HedgeMigration29To30,
            HedgeMigration30To31, HedgeMigration31To32, HedgeMigration32To33, HedgeMigration33To34,
            HedgeMigration34To35
        ).forEach { it.migrate(database.db) }
    }

    @After
    fun tearDown() = database.close()

    private fun insertSpread(id: Long, closed: Boolean, takeProfit: Long?) = database.exec(
        "INSERT INTO option_spread (id, openDate, type, sellStrike, buyStrike, sets, premiumTimes100, closeDate, realizedPnl, " +
            "takeProfitDate, takeProfitAmount, note, expiryDate) VALUES ($id, '2026-12-01', 'CALL', 48500, 48550, 1, 1200, " +
            (if (closed) "'2026-12-10', 130" else "NULL, NULL") + ", " +
            (if (takeProfit != null) "'2026-12-03', $takeProfit" else "NULL, NULL") + ", '備註$id', NULL)"
    )

    private fun insertTransfer(id: Long, amount: Long, reward: Long) = database.exec(
        "INSERT INTO futures_cash_transfer (id, date, direction, amount, cashAccountId, coreTransactionId, note, rewardAmount) " +
            "VALUES ($id, '2026-12-11', 'WITHDRAW', $amount, 1, NULL, '', $reward)"
    )

    @Test
    fun `已取利補 50 已平倉補三分之一 預留金留舊規則 設定已經改成 0 也一樣`() {
        database.exec(
            "INSERT INTO option_rent_config (id, pointValue, strikeDistanceBp, lossShareBp, takeProfitMultipleTimes100, takeProfitSpendBp, " +
                "rentKeepBp, rentBuyBackBp, donationYearlyTarget, strikeIntervalPoints, donationStartYear) " +
                "VALUES (1, 50, 100, 3333, 200, 0, 1000, 2000, 3600, 50, 2027)"
        )
        insertSpread(1, closed = true, takeProfit = 3_000)
        insertSpread(2, closed = true, takeProfit = null)
        insertSpread(3, closed = false, takeProfit = 3_000)
        insertSpread(4, closed = false, takeProfit = null)
        val old = "SELECT id, openDate, type, sellStrike, buyStrike, sets, premiumTimes100, closeDate, realizedPnl, " +
            "takeProfitDate, takeProfitAmount, note, expiryDate FROM option_spread ORDER BY id"
        val before = database.rows(old)

        HedgeMigration35To36.migrate(database.db)

        val tp = OptionSpread.LEGACY_TAKE_PROFIT_SPEND_BP
        val keep = OptionSettlementRatio.LEGACY.rentKeepBp
        val back = OptionSettlementRatio.LEGACY.rentBuyBackBp
        assertEquals(
            listOf("1|$tp|$keep|$back|null", "2|null|$keep|$back|null", "3|$tp|null|null|null", "4|null|null|null|null"),
            database.rows("SELECT id, takeProfitSpendBp, rentKeepBp, rentBuyBackBp, reserveSpendBp FROM option_spread ORDER BY id")
        )
        assertEquals(before, database.rows(old))
        // 現在的設定不動，之後記的照它
        assertEquals(listOf("0|1000|2000"), database.rows("SELECT takeProfitSpendBp, rentKeepBp, rentBuyBackBp FROM option_rent_config"))
    }

    @Test
    fun `舊的空單取利推回當時的 X 用它重算獎勵不變 一般出金是 null`() {
        insertTransfer(1, amount = 10_000, reward = 0)
        // 100 元以上的各種金額和 X：推回來的 X 都要和當初一樣
        val samples = listOf(101L, 999L, 12_345L, 87_654_321L).flatMap { amount -> (1L..100L).map { amount to it } }
        samples.forEachIndexed { i, (amount, pct) ->
            insertTransfer(i + 2L, amount, ShortProfitRewardCalculator.split(amount, pct).reward)
        }

        HedgeMigration35To36.migrate(database.db)

        assertEquals(listOf("null"), database.rows("SELECT rewardPct FROM futures_cash_transfer WHERE id = 1"))
        assertEquals(samples.map { it.second.toString() }, database.rows("SELECT rewardPct FROM futures_cash_transfer WHERE id > 1 ORDER BY id"))
    }
}
