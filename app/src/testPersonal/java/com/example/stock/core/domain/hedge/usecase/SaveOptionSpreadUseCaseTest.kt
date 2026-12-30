package com.example.stock.core.domain.hedge.usecase

import com.example.stock.core.domain.hedge.fake.FakeOptionRentConfigRepository
import com.example.stock.core.domain.hedge.fake.FakeOptionSpreadRepository
import com.example.stock.core.domain.hedge.model.HedgeInputException
import com.example.stock.core.domain.hedge.model.OptionEntry
import com.example.stock.core.domain.hedge.model.OptionExpiryKind
import com.example.stock.core.domain.hedge.model.OptionSettlementRatio
import com.example.stock.core.domain.hedge.model.OptionSpread
import com.example.stock.core.domain.hedge.model.OptionSpreadType
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.fail
import org.junit.Test

/** 卡 57：新增、平倉、輸入檢查。預算不夠時照樣可以存（小量試做，只提醒） */
class SaveOptionSpreadUseCaseTest {

    private val repository = FakeOptionSpreadRepository()
    private val configs = FakeOptionRentConfigRepository()
    private val save = SaveOptionSpreadUseCase(repository, configs)
    private val open = LocalDate(2026, 12, 1)

    private val call = OptionSpread(
        openDate = open,
        type = OptionSpreadType.CALL,
        sellStrike = 48_500L,
        buyStrike = 48_550L,
        sets = 1L,
        premiumTimes100 = 1_200L
    )

    private suspend fun assertRejected(spread: OptionSpread, reason: String) {
        try {
            save(spread)
            fail("應該擋下：$reason")
        } catch (e: HedgeInputException) {
            assertEquals(reason, e.reason)
        }
        assertEquals(emptyList<OptionSpread>(), repository.spreads.value)
    }

    @Test
    fun `新增 未平倉時清掉淨已實現損益`() = runTest {
        val id = save(call.copy(realizedPnl = 999L))
        val saved = repository.getById(id)!!
        assertEquals(1L, id)
        assertNull(saved.realizedPnl)
        assertNull(saved.closeDate)
    }

    @Test
    fun `平倉 填出場日和淨已實現損益後更新同一筆`() = runTest {
        val id = save(call)
        save(call.copy(id = id, closeDate = LocalDate(2026, 12, 17), realizedPnl = -2_491L))
        assertEquals(1, repository.spreads.value.size)
        assertEquals(-2_491L, repository.getById(id)!!.realizedPnl)
    }

    @Test
    fun `Bear Call 買方履約價要比賣方高`() = runTest {
        assertRejected(call.copy(buyStrike = 48_450L), "Bear Call 的買方履約價要比賣方高")
    }

    @Test
    fun `Bull Put 買方履約價要比賣方低`() = runTest {
        assertRejected(
            call.copy(type = OptionSpreadType.PUT, sellStrike = 49_300L, buyStrike = 49_350L),
            "Bull Put 的買方履約價要比賣方低"
        )
    }

    @Test
    fun `收到點數不能大於等於價差寬度`() = runTest {
        assertRejected(call.copy(premiumTimes100 = 5_000L), "收到點數要小於價差寬度")
    }

    @Test
    fun `組數和收到點數要大於 0`() = runTest {
        assertRejected(call.copy(sets = 0L), "組數要大於 0")
        assertRejected(call.copy(premiumTimes100 = 0L), "收到點數要大於 0")
    }

    @Test
    fun `平倉要填損益 出場日不能早於進場日`() = runTest {
        assertRejected(call.copy(closeDate = LocalDate(2026, 12, 17)), "平倉要填淨已實現損益（抄期貨商，已扣手續費稅）")
        assertRejected(call.copy(closeDate = LocalDate(2026, 11, 30), realizedPnl = 100L), "出場日不能早於進場日")
    }

    @Test
    fun `取利要同時有日期和金額 金額大於 0 日期不早於進場日`() = runTest {
        assertRejected(call.copy(takeProfitDate = open), "取利要同時有日期和金額")
        assertRejected(call.copy(takeProfitAmount = 3_000L), "取利要同時有日期和金額")
        assertRejected(call.copy(takeProfitDate = open, takeProfitAmount = 0L), "取利實收要大於 0")
        assertRejected(
            call.copy(takeProfitDate = LocalDate(2026, 11, 30), takeProfitAmount = 3_000L),
            "取利日不能早於進場日"
        )
    }

    @Test
    fun `取利存在同一組上 改價差不會弄丟`() = runTest {
        val id = save(call.copy(takeProfitDate = LocalDate(2026, 12, 3), takeProfitAmount = 3_000L))
        val saved = repository.getById(id)!!
        save(saved.copy(note = "改備註"))
        assertEquals(3_000L, repository.getById(id)!!.takeProfitAmount)
        assertEquals(LocalDate(2026, 12, 3), repository.getById(id)!!.takeProfitDate)
    }

    private fun setSpendBp(bp: Long) {
        configs.config.value = configs.config.value.copy(takeProfitSpendBp = bp)
    }

    private val taken = call.copy(takeProfitDate = open, takeProfitAmount = 3_000L)

    @Test
    fun `取利記下當時的比例 改設定後修改金額還是用原本的`() = runTest {
        val id = save(taken)
        assertEquals(5_000L, repository.getById(id)!!.takeProfitSpendBp)
        assertNull(repository.getById(id)!!.settlementRatio)

        setSpendBp(0L)
        // 畫面送來的不帶比例（或帶錯）都不影響
        save(taken.copy(id = id, takeProfitAmount = 4_000L, takeProfitSpendBp = null))
        assertEquals(5_000L, repository.getById(id)!!.takeProfitSpendBp)
        save(taken.copy(id = id, takeProfitSpendBp = 9_999L))
        assertEquals(5_000L, repository.getById(id)!!.takeProfitSpendBp)
    }

    @Test
    fun `清除取利再重記 算新的一次 用現在的比例`() = runTest {
        val id = save(taken)
        setSpendBp(0L)
        save(call.copy(id = id))
        assertNull(repository.getById(id)!!.takeProfitSpendBp)
        save(taken.copy(id = id))
        assertEquals(0L, repository.getById(id)!!.takeProfitSpendBp)
    }

    @Test
    fun `平倉記下當時的比例 退回的預留金跟取利可花比例 之後改損益不變`() = runTest {
        val id = save(taken)
        setSpendBp(0L)
        val closed = taken.copy(id = id, closeDate = LocalDate(2026, 12, 17), realizedPnl = 500L)
        save(closed)
        val atClose = OptionSettlementRatio(rentKeepBp = 3_333L, rentBuyBackBp = 3_333L, reserveSpendBp = 0L)
        assertEquals(atClose, repository.getById(id)!!.settlementRatio)
        assertEquals(5_000L, repository.getById(id)!!.takeProfitSpendBp)

        setSpendBp(3_000L)
        save(closed.copy(realizedPnl = 450L))
        assertEquals(atClose, repository.getById(id)!!.settlementRatio)

        // 改回未平倉再平倉：算新的一次
        save(taken.copy(id = id))
        assertNull(repository.getById(id)!!.settlementRatio)
        save(closed)
        assertEquals(3_000L, repository.getById(id)!!.settlementRatio!!.reserveSpendBp)
    }

    @Test
    fun `升級前平倉的組 修改後還是舊規則`() = runTest {
        val old = taken.copy(
            id = 7L, closeDate = LocalDate(2026, 12, 17), realizedPnl = 500L,
            takeProfitSpendBp = 5_000L, settlementRatio = OptionSettlementRatio.LEGACY
        )
        repository.spreads.value = listOf(old)
        setSpendBp(0L)
        save(old.copy(note = "改備註", settlementRatio = null, takeProfitSpendBp = null))
        assertEquals(old.copy(note = "改備註"), repository.getById(7L))
    }

    private val entry = OptionEntry(sellPremiumTimes100 = 3_000L, buyPremiumTimes100 = 1_800L, kind = OptionExpiryKind.WEDNESDAY, feePerLot = 18L)

    @Test
    fun `每組記著當時的手續費 改設定後平倉或取利都不變 平倉損益照抄不再扣`() = runTest {
        val id = save(call.copy(entry = entry))
        configs.config.value = configs.config.value.copy(feeWednesday = 25L)
        val saved = repository.getById(id)!!
        save(saved.copy(closeDate = LocalDate(2026, 12, 9), realizedPnl = 561L, takeProfitDate = open, takeProfitAmount = 3_000L))

        val closed = repository.getById(id)!!
        assertEquals(entry, closed.entry)
        assertEquals(561L, closed.realizedPnl)
    }

    @Test
    fun `兩腳點數不合理要擋`() = runTest {
        assertRejected(call.copy(entry = entry.copy(buyPremiumTimes100 = 0L)), "買方點數要大於 0")
        assertRejected(call.copy(entry = entry.copy(buyPremiumTimes100 = 3_000L)), "賣方點數要比買方點數高")
        assertRejected(call.copy(premiumTimes100 = 1_300L, entry = entry), "收到點數要等於賣方點數減買方點數")
    }

    @Test
    fun `一組最大虧損超過預算也照樣能存`() = runTest {
        // 寬 100、收 10 點 → 最大虧損 4,500，比 107 萬名目的預算 3,566 大；存檔不檢查預算
        val id = save(call.copy(sellStrike = 49_600L, buyStrike = 49_700L, premiumTimes100 = 1_000L))
        assertEquals(1L, id)
    }
}
