package com.example.stock.core.domain.hedge.decision

import com.example.stock.core.domain.hedge.fake.FakeHedgeDecisionContextSource
import com.example.stock.core.domain.hedge.fake.FakeHedgeDecisionLogRepository
import com.example.stock.core.domain.hedge.fake.HedgeTestEnvironment
import com.example.stock.core.domain.hedge.model.HedgeInputException
import com.example.stock.core.domain.hedge.usecase.ApplyHedgeRatioPresetUseCase
import com.example.stock.core.domain.hedge.usecase.ApplyHedgeWithdrawPresetUseCase
import com.example.stock.core.domain.hedge.usecase.SaveHedgeRatioPresetUseCase
import com.example.stock.core.domain.hedge.usecase.SaveHedgeWithdrawPresetUseCase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 避險決策紀錄（2026-12-19）：切換預設組時記一筆，原因選填 */
class SwitchHedgePresetUseCasesTest {

    private val env = HedgeTestEnvironment()
    private val logs = FakeHedgeDecisionLogRepository()
    private val context = FakeHedgeDecisionContextSource(HedgeDecisionContext(maintenancePctTimes100 = 31667L, hedgeRatioBp = 1916L))
    private val saveRatio = SaveHedgeRatioPresetUseCase(env.ratioPresets)
    private val saveWithdraw = SaveHedgeWithdrawPresetUseCase(env.withdrawPresets)
    private val switchRatio = SwitchHedgeRatioPresetUseCase(
        ApplyHedgeRatioPresetUseCase(env.ratioPresets, env.rules),
        env.ratioPresets,
        env.rules,
        logs,
        context,
        env.clock
    )
    private val switchWithdraw = SwitchHedgeWithdrawPresetUseCase(
        ApplyHedgeWithdrawPresetUseCase(env.withdrawPresets, env.rules),
        env.withdrawPresets,
        env.rules,
        logs,
        context,
        env.clock
    )
    private val updateReason = UpdateHedgeDecisionReasonUseCase(logs)
    private val delete = DeleteHedgeDecisionLogUseCase(logs)

    init {
        env.clock.today = LocalDate(2026, 12, 19)
        env.clock.now = Instant.parse("2026-12-19T06:30:00Z")
    }

    @Test
    fun `切換空單比例：規則換掉，記下前後的組、數字、原因和當時狀態`() = runTest {
        val normal = saveRatio.add("平常", 2500L, 3000L, 3500L)
        val drop = saveRatio.add("跌多", 3500L, 4000L, 4500L)
        switchRatio(normal)
        logs.logs.value = emptyList()

        val id = switchRatio(drop, "  大盤跌破季線\n先加空單  ")

        assertNotNull(id)
        assertEquals(4000L, env.rules.rules.value.targetBp)
        assertEquals(drop, env.rules.rules.value.selectedRatioPresetId)
        val log = logs.logs.value.single()
        assertEquals(LocalDate(2026, 12, 19), log.date)
        assertEquals(Instant.parse("2026-12-19T06:30:00Z"), log.createdAt)
        assertEquals(HedgeDecisionKind.RATIO, log.kind)
        assertEquals(normal, log.fromPresetId)
        assertEquals("平常", log.fromName)
        assertEquals("25%–35%（目標 30%）", log.fromSummary)
        assertEquals(drop, log.toPresetId)
        assertEquals("跌多", log.toName)
        assertEquals("35%–45%（目標 40%）", log.toSummary)
        assertEquals("大盤跌破季線 先加空單", log.reason)
        assertEquals(31667L, log.maintenancePctTimes100)
        assertEquals(1916L, log.hedgeRatioBp)
    }

    @Test
    fun `切換前不屬於任何一組時 fromName 是 null，數字用當時的規則`() = runTest {
        env.rules.rules.value = env.rules.rules.value.copy(lowerBandBp = 2000L, targetBp = 2500L, upperBandBp = 3050L)
        val drop = saveRatio.add("跌多", 3500L, 4000L, 4500L)

        switchRatio(drop)

        val log = logs.logs.value.single()
        assertNull(log.fromPresetId)
        assertNull(log.fromName)
        assertEquals("20%–30.5%（目標 25%）", log.fromSummary)
        assertEquals("", log.reason)
    }

    @Test
    fun `已經是這一組時不切也不記`() = runTest {
        val normal = saveRatio.add("平常", 2500L, 3000L, 3500L)
        switchRatio(normal)

        assertNull(switchRatio(normal, "再按一次"))
        assertEquals(1, logs.logs.value.size)
    }

    @Test
    fun `這一組已經刪掉：丟例外、規則不動、不記`() = runTest {
        val before = env.rules.rules.value
        val error = try {
            switchRatio(99L)
            null
        } catch (e: HedgeInputException) {
            e
        }

        assertNotNull(error)
        assertEquals(before, env.rules.rules.value)
        assertTrue(logs.logs.value.isEmpty())
    }

    @Test
    fun `讀不到當時狀態也照樣切換，兩格留空`() = runTest {
        context.fail = true
        val drop = saveRatio.add("跌多", 3500L, 4000L, 4500L)

        switchRatio(drop, "測試")

        assertEquals(drop, env.rules.rules.value.selectedRatioPresetId)
        val log = logs.logs.value.single()
        assertNull(log.maintenancePctTimes100)
        assertNull(log.hedgeRatioBp)
        assertEquals("測試", log.reason)
    }

    @Test
    fun `切換出金門檻：記下前後的三個百分比`() = runTest {
        val normal = saveWithdraw.add("平常", 200L, 300L, 400L)
        val drop = saveWithdraw.add("跌多", 150L, 200L, 300L)
        switchWithdraw(normal)

        switchWithdraw(drop, "跌多留現金")

        val log = logs.logs.value.last()
        assertEquals(HedgeDecisionKind.WITHDRAW, log.kind)
        assertEquals("平常", log.fromName)
        assertEquals("≥ 400% 出金降回 300%，低於 200% 要補", log.fromSummary)
        assertEquals("≥ 300% 出金降回 200%，低於 150% 要補", log.toSummary)
        assertEquals(drop, env.rules.rules.value.selectedWithdrawPresetId)
        assertEquals(2, logs.logs.value.size)
    }

    @Test
    fun `預設組之後改名或刪掉，紀錄還是當時的名稱`() = runTest {
        val drop = saveRatio.add("跌多", 3500L, 4000L, 4500L)
        switchRatio(drop)

        env.ratioPresets.delete(drop)

        assertEquals("跌多", logs.observeAll().first().single().toName)
    }

    @Test
    fun `補原因、改原因、刪除`() = runTest {
        val drop = saveRatio.add("跌多", 3500L, 4000L, 4500L)
        val id = switchRatio(drop)!!

        updateReason(id, " 忘了寫：外資連賣 ")
        assertEquals("忘了寫：外資連賣", logs.logs.value.single().reason)

        delete(id)
        assertTrue(logs.logs.value.isEmpty())
        assertEquals(drop, env.rules.rules.value.selectedRatioPresetId)
    }

    @Test
    fun `原因超過上限截掉`() = runTest {
        val drop = saveRatio.add("跌多", 3500L, 4000L, 4500L)

        switchRatio(drop, "字".repeat(HedgeDecisionLog.REASON_MAX_LENGTH + 20))

        assertEquals(HedgeDecisionLog.REASON_MAX_LENGTH, logs.logs.value.single().reason.length)
    }
}
