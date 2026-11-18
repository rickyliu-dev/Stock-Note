package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.CheckpointStatus
import com.example.stock.core.domain.hedge.model.HedgeRules
import com.example.stock.core.domain.hedge.model.RebalanceReason
import java.math.BigDecimal
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 預期值來自 docs/避險功能架構.md 10.4 */
class CheckpointEvaluatorTest {

    private val rules = HedgeRules.DEFAULT

    /** 離任何結算週都很遠的一天，用在只測市值變動的案例 */
    private val ordinaryDay = LocalDate(2026, 11, 25)

    private fun evaluate(
        currentBase: Long,
        lastBase: Long?,
        months: List<String> = emptyList(),
        today: LocalDate = ordinaryDay
    ) = CheckpointEvaluator.evaluate(currentBase, lastBase, months, today, rules)

    @Test
    fun `上漲剛好 10 趴時到檢查點`() {
        val result = evaluate(currentBase = 1_177_000L, lastBase = 1_070_000L)

        assertEquals(CheckpointStatus.Reached(RebalanceReason.VALUE_MOVE), result.status)
    }

    @Test
    fun `上漲差 1 元不到 10 趴時未到檢查點`() {
        val result = evaluate(currentBase = 1_176_999L, lastBase = 1_070_000L)

        assertEquals(CheckpointStatus.NotReached, result.status)
        assertFalse(result.valueMoveReached)
    }

    @Test
    fun `下跌剛好 10 趴時到檢查點`() {
        val result = evaluate(currentBase = 963_000L, lastBase = 1_070_000L)

        assertEquals(CheckpointStatus.Reached(RebalanceReason.VALUE_MOVE), result.status)
    }

    @Test
    fun `下跌差 1 元不到 10 趴時未到檢查點`() {
        assertEquals(CheckpointStatus.NotReached, evaluate(currentBase = 963_001L, lastBase = 1_070_000L).status)
    }

    @Test
    fun `沒有再平衡紀錄時狀態為 NO_BASELINE`() {
        val result = evaluate(currentBase = 1_070_000L, lastBase = null)

        assertEquals(CheckpointStatus.NoBaseline, result.status)
        assertNull(result.baseChange)
    }

    @Test
    fun `契約 202612 今天是結算週的星期一時因結算到檢查點`() {
        val result = evaluate(
            currentBase = 1_070_000L,
            lastBase = 1_070_000L,
            months = listOf("202612"),
            today = LocalDate(2026, 12, 14)
        )

        assertEquals(CheckpointStatus.Reached(RebalanceReason.SETTLEMENT), result.status)
        assertEquals(LocalDate(2026, 12, 16), result.nextSettlementDate)
        assertEquals(2, result.daysToSettlement)
    }

    @Test
    fun `契約 202612 今天是結算週前的星期五時不因結算觸發`() {
        val result = evaluate(
            currentBase = 1_070_000L,
            lastBase = 1_070_000L,
            months = listOf("202612"),
            today = LocalDate(2026, 12, 11)
        )

        assertEquals(CheckpointStatus.NotReached, result.status)
        assertFalse(result.settlementReached)
        assertEquals(LocalDate(2026, 12, 16), result.nextSettlementDate)
        assertEquals(5, result.daysToSettlement)
    }

    @Test
    fun `結算日當天仍算檢查點 隔天就不算`() {
        val onSettlementDay = evaluate(1_070_000L, 1_070_000L, listOf("202612"), LocalDate(2026, 12, 16))
        val dayAfter = evaluate(1_070_000L, 1_070_000L, listOf("202612"), LocalDate(2026, 12, 17))

        assertTrue(onSettlementDay.settlementReached)
        assertEquals(0, onSettlementDay.daysToSettlement)
        assertEquals(CheckpointStatus.NotReached, dayAfter.status)
        assertNull(dayAfter.nextSettlementDate)
    }

    @Test
    fun `結算週的星期一已記錄再平衡 星期二不再因結算觸發`() {
        val result = CheckpointEvaluator.evaluate(
            currentBase = 1_070_000L,
            lastRebalanceBase = 1_070_000L,
            openContractMonths = listOf("202612"),
            today = LocalDate(2026, 12, 15),
            rules = rules,
            lastRebalanceDate = LocalDate(2026, 12, 14)
        )

        assertEquals(CheckpointStatus.NotReached, result.status)
        assertFalse(result.settlementReached)
        assertTrue(result.settlementHandled)
    }

    @Test
    fun `上次再平衡在結算週之前 結算週照常觸發`() {
        val result = CheckpointEvaluator.evaluate(
            currentBase = 1_070_000L,
            lastRebalanceBase = 1_070_000L,
            openContractMonths = listOf("202612"),
            today = LocalDate(2026, 12, 15),
            rules = rules,
            lastRebalanceDate = LocalDate(2026, 12, 11)
        )

        assertEquals(CheckpointStatus.Reached(RebalanceReason.SETTLEMENT), result.status)
        assertFalse(result.settlementHandled)
    }

    @Test
    fun `結算週已處理但市值變動達 10 趴時仍到檢查點`() {
        val result = CheckpointEvaluator.evaluate(
            currentBase = 1_177_000L,
            lastRebalanceBase = 1_070_000L,
            openContractMonths = listOf("202612"),
            today = LocalDate(2026, 12, 15),
            rules = rules,
            lastRebalanceDate = LocalDate(2026, 12, 14)
        )

        assertEquals(CheckpointStatus.Reached(RebalanceReason.VALUE_MOVE), result.status)
    }

    @Test
    fun `上一個結算週記錄的再平衡不影響下一個結算週`() {
        val result = CheckpointEvaluator.evaluate(
            currentBase = 1_070_000L,
            lastRebalanceBase = 1_070_000L,
            openContractMonths = listOf("202701"),
            today = LocalDate(2027, 1, 18),
            rules = rules,
            lastRebalanceDate = LocalDate(2026, 12, 14)
        )

        // 202701 的結算日是 2027-01-20（星期三），結算週從 2027-01-18 開始
        assertEquals(CheckpointStatus.Reached(RebalanceReason.SETTLEMENT), result.status)
    }

    @Test
    fun `有多個月份時看最近到期的那一個`() {
        val result = evaluate(
            currentBase = 1_070_000L,
            lastBase = 1_070_000L,
            months = listOf("202701", "202612", "202612"),
            today = LocalDate(2026, 12, 15)
        )

        assertEquals(LocalDate(2026, 12, 16), result.nextSettlementDate)
        assertTrue(result.settlementReached)
    }

    @Test
    fun `市值變動與結算同時成立時原因以市值變動為主`() {
        val result = evaluate(
            currentBase = 1_177_000L,
            lastBase = 1_070_000L,
            months = listOf("202612"),
            today = LocalDate(2026, 12, 14)
        )

        assertEquals(CheckpointStatus.Reached(RebalanceReason.VALUE_MOVE), result.status)
        assertTrue(result.settlementReached)
    }

    @Test
    fun `變動百分比以上次再平衡的基礎為分母`() {
        val result = evaluate(currentBase = 1_136_340L, lastBase = 1_070_000L)

        // (1,136,340 − 1,070,000) ÷ 1,070,000 = 6.2%
        assertEquals(BigDecimal("6.2"), HedgeDisplayRounding.ratioToPercent(result.baseChange!!))
    }

    @Test
    fun `上次的基礎是 0 時不會除以 0`() {
        val result = evaluate(currentBase = 500_000L, lastBase = 0L)

        assertEquals(CheckpointStatus.Reached(RebalanceReason.VALUE_MOVE), result.status)
        assertNull(result.baseChange)
    }

    @Test
    fun `觸發幅度改成 1 趴後小幅變動就到檢查點`() {
        val result = CheckpointEvaluator.evaluate(
            currentBase = 1_081_000L,
            lastRebalanceBase = 1_070_000L,
            openContractMonths = emptyList(),
            today = ordinaryDay,
            rules = rules.copy(rebalanceTriggerBp = 100L)
        )

        assertEquals(CheckpointStatus.Reached(RebalanceReason.VALUE_MOVE), result.status)
    }
}
