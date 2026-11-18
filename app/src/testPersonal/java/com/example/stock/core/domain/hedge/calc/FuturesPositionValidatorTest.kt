package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.FuturesPosition
import com.example.stock.core.domain.hedge.model.FuturesSide
import com.example.stock.core.domain.hedge.model.HedgeInputException
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FuturesPositionValidatorTest {

    private val valid = FuturesPosition(
        contractCode = "SRF",
        contractMonth = "202612",
        side = FuturesSide.SHORT,
        lots = 2L,
        openDate = LocalDate(2026, 11, 2),
        openPriceTimes100 = 10_250L,
        openFeeAndTax = 40L
    )

    private fun errorOf(block: () -> Unit): Throwable? = runCatching(block).exceptionOrNull()

    private fun assertRejected(block: () -> Unit) {
        assertTrue(errorOf(block) is HedgeInputException)
    }

    @Test
    fun `合法的未平倉部位通過驗證`() {
        assertNull(errorOf { FuturesPositionValidator.validate(valid) })
    }

    @Test
    fun `口數為 0 時拒絕`() {
        assertRejected { FuturesPositionValidator.validate(valid.copy(lots = 0L)) }
    }

    @Test
    fun `進場價為 0 時拒絕`() {
        assertRejected { FuturesPositionValidator.validate(valid.copy(openPriceTimes100 = 0L)) }
    }

    @Test
    fun `月份不是 yyyyMM 時拒絕`() {
        assertRejected { FuturesPositionValidator.validate(valid.copy(contractMonth = "2026-12")) }
    }

    @Test
    fun `平倉口數超過未平倉口數時拒絕`() {
        assertRejected {
            FuturesPositionValidator.validateClose(valid, closeLots = 3L, LocalDate(2026, 11, 20), 10_000L, 20L)
        }
    }

    @Test
    fun `出場日早於進場日時拒絕`() {
        assertRejected {
            FuturesPositionValidator.validateClose(valid, closeLots = 1L, LocalDate(2026, 11, 1), 10_000L, 20L)
        }
    }

    @Test
    fun `出場日與進場日同一天可以`() {
        assertNull(
            errorOf {
                FuturesPositionValidator.validateClose(valid, closeLots = 2L, LocalDate(2026, 11, 2), 10_000L, 20L)
            }
        )
    }

    @Test
    fun `已平倉的部位只填出場日沒填出場價時拒絕`() {
        assertRejected { FuturesPositionValidator.validate(valid.copy(closeDate = LocalDate(2026, 11, 20))) }
    }
}
