package com.example.stock.core.domain.hedge.usecase

import com.example.stock.core.domain.hedge.fake.FakeFuturesContractSpecRepository
import com.example.stock.core.domain.hedge.fake.FakeFuturesManualPriceRepository
import com.example.stock.core.domain.hedge.fake.FakeFuturesPositionRepository
import com.example.stock.core.domain.hedge.fake.FakeHedgeClock
import com.example.stock.core.domain.hedge.model.FuturesPosition
import com.example.stock.core.domain.hedge.model.FuturesSide
import com.example.stock.core.domain.hedge.model.HedgeInputException
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 期貨部位的新增、平倉、手動現價、契約設定（卡 3-3） */
class FuturesPositionUseCasesTest {

    private val positions = FakeFuturesPositionRepository()
    private val specs = FakeFuturesContractSpecRepository()
    private val manualPrices = FakeFuturesManualPriceRepository()
    private val clock = FakeHedgeClock()

    private val addPosition = AddFuturesPositionUseCase(positions, specs)
    private val closePosition = CloseFuturesPositionUseCase(positions)
    private val setManualPrice = SetFuturesManualPriceUseCase(manualPrices, clock)
    private val updateSpec = UpdateFuturesContractSpecUseCase(specs)
    private val deleteSpec = DeleteFuturesContractSpecUseCase(specs, positions)

    private val threeLots = FuturesPosition(
        contractCode = "SRF",
        contractMonth = "202612",
        side = FuturesSide.SHORT,
        lots = 3L,
        openDate = LocalDate(2026, 11, 2),
        openPriceTimes100 = 10_250L,
        openFeeAndTax = 50L
    )

    private suspend fun errorOf(block: suspend () -> Unit): Throwable? =
        try {
            block()
            null
        } catch (e: HedgeInputException) {
            e
        }

    @Test
    fun `新增部位後可以查到 而且 id 由資料庫產生`() = runTest {
        val id = addPosition(threeLots.copy(id = 999L))

        assertEquals(threeLots.copy(id = id), positions.getById(id))
    }

    @Test
    fun `口數為 0 的部位不會寫入`() = runTest {
        assertNotNull(errorOf { addPosition(threeLots.copy(lots = 0L)) })
        assertTrue(positions.positions.value.isEmpty())
    }

    @Test
    fun `契約代碼不在契約設定裡時不會寫入`() = runTest {
        assertNotNull(errorOf { addPosition(threeLots.copy(contractCode = "XYZ")) })
        assertTrue(positions.positions.value.isEmpty())
    }

    @Test
    fun `部分平倉會拆成已平倉 1 口 17 元與剩下 2 口 33 元兩列`() = runTest {
        val id = addPosition(threeLots)

        closePosition(id, closeLots = 1L, closeDate = LocalDate(2026, 11, 20), closePriceTimes100 = 10_000L, closeFeeAndTax = 20L)

        val all = positions.positions.value
        assertEquals(2, all.size)
        assertEquals(1, positions.splitCloseCalls)

        val closed = all.first { !it.isOpen }
        assertEquals(id, closed.id)
        assertEquals(1L, closed.lots)
        assertEquals(17L, closed.openFeeAndTax)

        val remaining = all.first { it.isOpen }
        assertEquals(2L, remaining.lots)
        assertEquals(33L, remaining.openFeeAndTax)
    }

    @Test
    fun `全部平倉不拆列`() = runTest {
        val id = addPosition(threeLots)

        closePosition(id, closeLots = 3L, closeDate = LocalDate(2026, 11, 20), closePriceTimes100 = 10_000L, closeFeeAndTax = 60L)

        val all = positions.positions.value
        assertEquals(1, all.size)
        assertEquals(0, positions.splitCloseCalls)
        assertEquals(3L, all.single().lots)
        assertEquals(50L, all.single().openFeeAndTax)
        assertEquals(LocalDate(2026, 11, 20), all.single().closeDate)
    }

    @Test
    fun `平倉口數超過未平倉口數時不動資料`() = runTest {
        val id = addPosition(threeLots)

        assertNotNull(errorOf { closePosition(id, 4L, LocalDate(2026, 11, 20), 10_000L, 20L) })
        assertEquals(listOf(threeLots.copy(id = id)), positions.positions.value)
    }

    @Test
    fun `出場日早於進場日時不動資料`() = runTest {
        val id = addPosition(threeLots)

        assertNotNull(errorOf { closePosition(id, 1L, LocalDate(2026, 11, 1), 10_000L, 20L) })
        assertTrue(positions.positions.value.single().isOpen)
    }

    @Test
    fun `已經平倉的部位不能再平倉一次`() = runTest {
        val id = addPosition(threeLots)
        closePosition(id, 3L, LocalDate(2026, 11, 20), 10_000L, 60L)

        assertNotNull(errorOf { closePosition(id, 1L, LocalDate(2026, 11, 21), 10_000L, 20L) })
    }

    @Test
    fun `手動現價以契約加月份為單位 寫入時記下輸入時間`() = runTest {
        setManualPrice("SRF", "202612", 10_180L)

        val saved = manualPrices.prices.value.single()
        assertEquals(10_180L, saved.priceTimes100)
        assertEquals(clock.now, saved.updatedAt)
    }

    @Test
    fun `手動現價傳入 null 代表清除`() = runTest {
        setManualPrice("SRF", "202612", 10_180L)
        setManualPrice("SRF", "202612", null)

        assertTrue(manualPrices.prices.value.isEmpty())
    }

    @Test
    fun `手動現價為 0 或月份格式不對時不寫入`() = runTest {
        assertNotNull(errorOf { setManualPrice("SRF", "202612", 0L) })
        assertNotNull(errorOf { setManualPrice("SRF", "12月", 10_180L) })
        assertTrue(manualPrices.prices.value.isEmpty())
    }

    @Test
    fun `可以修改每口原始保證金`() = runTest {
        val srf = specs.specs.value.first { it.code == "SRF" }

        updateSpec(srf.copy(originalMarginPerLot = 10_000L))

        assertEquals(10_000L, specs.specs.value.first { it.code == "SRF" }.originalMarginPerLot)
    }

    @Test
    fun `契約乘數為 0 時不儲存`() = runTest {
        val srf = specs.specs.value.first { it.code == "SRF" }

        assertNotNull(errorOf { updateSpec(srf.copy(multiplier = 0L)) })
        assertEquals(1_000L, specs.specs.value.first { it.code == "SRF" }.multiplier)
    }

    @Test
    fun `契約有部位在用時刪除被拒絕`() = runTest {
        addPosition(threeLots)

        assertNotNull(errorOf { deleteSpec("SRF") })
        assertNotNull(specs.specs.value.firstOrNull { it.code == "SRF" })
    }

    @Test
    fun `契約沒有部位在用時可以刪除`() = runTest {
        addPosition(threeLots)

        assertNull(errorOf { deleteSpec("TX") })
        assertNull(specs.specs.value.firstOrNull { it.code == "TX" })
    }
}
