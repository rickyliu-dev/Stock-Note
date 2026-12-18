package com.example.stock.core.domain.hedge.usecase

import com.example.stock.core.domain.hedge.fake.HedgeTestEnvironment
import com.example.stock.core.domain.hedge.model.HedgeInputException
import com.example.stock.core.domain.hedge.model.HedgeWithdrawPreset
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/** 出金門檻預設組（2026-12-18）：維持率下限、基準、出金門檻一組，避險頁一鍵切換 */
class HedgeWithdrawPresetUseCasesTest {

    private val env = HedgeTestEnvironment()
    private val presets = env.withdrawPresets
    private val save = SaveHedgeWithdrawPresetUseCase(presets)
    private val applyPreset = ApplyHedgeWithdrawPresetUseCase(presets, env.rules)
    private val delete = DeleteHedgeWithdrawPresetUseCase(presets)
    private val observe = ObserveHedgeWithdrawPresetsUseCase(presets, env.rules)
    private val updateRules = UpdateHedgeRulesUseCase(env.rules, env.ratioPresets, presets)
    private val saveRatio = SaveHedgeRatioPresetUseCase(env.ratioPresets)
    private val applyRatio = ApplyHedgeRatioPresetUseCase(env.ratioPresets, env.rules)

    /** 輸入不合法要丟 HedgeInputException */
    private suspend fun assertRejected(block: suspend () -> Unit) {
        val error = try {
            block()
            null
        } catch (e: HedgeInputException) {
            e
        }
        assertNotNull(error)
    }

    private fun maintenance() = env.rules.rules.value.let {
        listOf(it.maintenanceFloorPct, it.maintenanceBasePct, it.withdrawTriggerPct)
    }

    @Test
    fun `切換只改維持率三個數字和選中的組，空單比例和 X% 不動`() = runTest {
        env.rules.rules.value = env.rules.rules.value.copy(shortProfitRewardPct = 20L, targetBp = 3200L)
        val id = save.add("跌多", floorPct = 150L, basePct = 200L, withdrawTriggerPct = 300L)

        applyPreset(id)

        val rules = env.rules.rules.value
        assertEquals(listOf(150L, 200L, 300L), maintenance())
        assertEquals(id, rules.selectedWithdrawPresetId)
        assertEquals(20L, rules.shortProfitRewardPct)
        assertEquals(3200L, rules.targetBp)
        assertEquals(id, observe().first().selectedId)
    }

    @Test
    fun `兩組來回切換`() = runTest {
        val normal = save.add("平常", 200L, 300L, 400L)
        val drop = save.add("跌多", 150L, 200L, 300L)

        applyPreset(drop)
        applyPreset(normal)

        assertEquals(listOf(200L, 300L, 400L), maintenance())
        assertEquals(normal, env.rules.rules.value.selectedWithdrawPresetId)
    }

    @Test
    fun `和空單比例預設組各選各的，互不影響`() = runTest {
        val ratio = saveRatio.add("跌多", 3500L, 4000L, 4500L)
        val withdraw = save.add("跌多", 150L, 200L, 300L)

        applyRatio(ratio)
        applyPreset(withdraw)

        val rules = env.rules.rules.value
        assertEquals(ratio, rules.selectedRatioPresetId)
        assertEquals(withdraw, rules.selectedWithdrawPresetId)
        assertEquals(4000L, rules.targetBp)
        assertEquals(listOf(150L, 200L, 300L), maintenance())
    }

    @Test
    fun `新增時名稱空白、太長、重複或三個數字大小不對都不接受`() = runTest {
        save.add("平常", 200L, 300L, 400L)

        assertRejected { save.add("  ", 150L, 200L, 300L) }
        assertRejected { save.add("一".repeat(HedgeWithdrawPreset.NAME_MAX_LENGTH + 1), 150L, 200L, 300L) }
        assertRejected { save.add(" 平常 ", 150L, 200L, 300L) }
        assertRejected { save.add("跌多", 0L, 200L, 300L) }
        assertRejected { save.add("跌多", 200L, 200L, 300L) }
        assertRejected { save.add("跌多", 150L, 300L, 300L) }
        assertEquals(1, presets.presets.value.size)
    }

    @Test
    fun `改名去掉前後空白，不能和別組同名，可以和自己原本同名`() = runTest {
        val a = save.add("平常", 200L, 300L, 400L)
        save.add("跌多", 150L, 200L, 300L)

        save.rename(a, " 盤整 ")
        assertEquals("盤整", presets.getById(a)?.name)

        save.rename(a, "盤整")
        assertRejected { save.rename(a, "跌多") }
    }

    @Test
    fun `選中那組在設定頁改了數字，存規則時一起存回那一組`() = runTest {
        val id = save.add("平常", 200L, 300L, 400L)
        applyPreset(id)

        updateRules(env.rules.rules.value.copy(withdrawTriggerPct = 350L))

        val preset = presets.getById(id)!!
        assertEquals(listOf(200L, 300L, 350L), listOf(preset.maintenanceFloorPct, preset.maintenanceBasePct, preset.withdrawTriggerPct))
        assertEquals(id, env.rules.rules.value.selectedWithdrawPresetId)
    }

    @Test
    fun `沒有選任何一組時，存規則不會改到預設組`() = runTest {
        val id = save.add("平常", 200L, 300L, 400L)

        updateRules(env.rules.rules.value.copy(withdrawTriggerPct = 350L))

        assertEquals(400L, presets.getById(id)?.withdrawTriggerPct)
        assertNull(env.rules.rules.value.selectedWithdrawPresetId)
    }

    @Test
    fun `刪掉選中的那組：數字保持現在的值，讀到的選中組變成沒有，下次存規則清掉`() = runTest {
        val id = save.add("跌多", 150L, 200L, 300L)
        applyPreset(id)

        delete(id)

        assertNull(observe().first().selectedId)
        assertEquals(listOf(150L, 200L, 300L), maintenance())

        updateRules(env.rules.rules.value)
        assertNull(env.rules.rules.value.selectedWithdrawPresetId)
    }

    @Test
    fun `切換到已刪掉的組會提示`() = runTest {
        val id = save.add("跌多", 150L, 200L, 300L)
        delete(id)

        assertRejected { applyPreset(id) }
    }
}
