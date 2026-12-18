package com.example.stock.core.domain.hedge.usecase

import com.example.stock.core.domain.hedge.fake.HedgeTestEnvironment
import com.example.stock.core.domain.hedge.model.HedgeInputException
import com.example.stock.core.domain.hedge.model.HedgeRatioPreset
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertNotNull
import org.junit.Test

/** 空單比例預設組（2026-12-17）：三個比例一組，避險頁一鍵切換 */
class HedgeRatioPresetUseCasesTest {

    private val env = HedgeTestEnvironment()
    private val presets = env.ratioPresets
    private val save = SaveHedgeRatioPresetUseCase(presets)
    private val applyPreset = ApplyHedgeRatioPresetUseCase(presets, env.rules)
    private val delete = DeleteHedgeRatioPresetUseCase(presets)
    private val observe = ObserveHedgeRatioPresetsUseCase(presets, env.rules)
    private val updateRules = UpdateHedgeRulesUseCase(env.rules, presets, env.withdrawPresets)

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

    @Test
    fun `切換只改三個比例和選中的組，其他規則不動`() = runTest {
        env.rules.rules.value = env.rules.rules.value.copy(shortProfitRewardPct = 20L, withdrawTriggerPct = 350L)
        val id = save.add("跌多", lowerBandBp = 3500L, targetBp = 4000L, upperBandBp = 4500L)

        applyPreset(id)

        val rules = env.rules.rules.value
        assertEquals(3500L, rules.lowerBandBp)
        assertEquals(4000L, rules.targetBp)
        assertEquals(4500L, rules.upperBandBp)
        assertEquals(id, rules.selectedRatioPresetId)
        assertEquals(20L, rules.shortProfitRewardPct)
        assertEquals(350L, rules.withdrawTriggerPct)
        assertEquals(id, observe().first().selectedId)
    }

    @Test
    fun `兩組來回切換`() = runTest {
        val normal = save.add("平常", 2500L, 3000L, 3500L)
        val drop = save.add("跌多", 3500L, 4000L, 4500L)

        applyPreset(drop)
        applyPreset(normal)

        val rules = env.rules.rules.value
        assertEquals(listOf(2500L, 3000L, 3500L), listOf(rules.lowerBandBp, rules.targetBp, rules.upperBandBp))
        assertEquals(normal, rules.selectedRatioPresetId)
    }

    @Test
    fun `新增時名稱空白、太長、重複或比例大小不對都不接受`() = runTest {
        save.add("平常", 2500L, 3000L, 3500L)

        assertRejected { save.add("  ", 2500L, 3000L, 3500L) }
        assertRejected { save.add("一".repeat(HedgeRatioPreset.NAME_MAX_LENGTH + 1), 2500L, 3000L, 3500L) }
        assertRejected { save.add(" 平常 ", 2000L, 2500L, 3000L) }
        assertRejected { save.add("跌多", 3000L, 3000L, 3500L) }
        assertRejected { save.add("跌多", 2500L, 3600L, 3500L) }
        assertEquals(1, presets.presets.value.size)
    }

    @Test
    fun `改名去掉前後空白，不能和別組同名，可以和自己原本同名`() = runTest {
        val a = save.add("平常", 2500L, 3000L, 3500L)
        save.add("跌多", 3500L, 4000L, 4500L)

        save.rename(a, " 盤整 ")
        assertEquals("盤整", presets.getById(a)?.name)

        save.rename(a, "盤整")
        assertRejected { save.rename(a, "跌多") }
    }

    @Test
    fun `選中那組在設定頁改了比例，存規則時一起存回那一組`() = runTest {
        val id = save.add("平常", 2500L, 3000L, 3500L)
        applyPreset(id)

        updateRules(env.rules.rules.value.copy(lowerBandBp = 2000L, targetBp = 2800L))

        val preset = presets.getById(id)!!
        assertEquals(listOf(2000L, 2800L, 3500L), listOf(preset.lowerBandBp, preset.targetBp, preset.upperBandBp))
        assertEquals(id, env.rules.rules.value.selectedRatioPresetId)
    }

    @Test
    fun `沒有選任何一組時，存規則不會改到預設組`() = runTest {
        val id = save.add("平常", 2500L, 3000L, 3500L)

        updateRules(env.rules.rules.value.copy(lowerBandBp = 2000L))

        assertEquals(2500L, presets.getById(id)?.lowerBandBp)
        assertNull(env.rules.rules.value.selectedRatioPresetId)
    }

    @Test
    fun `刪掉選中的那組：比例保持現在的值，讀到的選中組變成沒有，下次存規則清掉`() = runTest {
        val id = save.add("跌多", 3500L, 4000L, 4500L)
        applyPreset(id)

        delete(id)

        assertNull(observe().first().selectedId)
        assertEquals(4000L, env.rules.rules.value.targetBp)

        updateRules(env.rules.rules.value)
        assertNull(env.rules.rules.value.selectedRatioPresetId)
    }

    @Test
    fun `切換到已刪掉的組會提示`() = runTest {
        val id = save.add("跌多", 3500L, 4000L, 4500L)
        delete(id)

        assertRejected { applyPreset(id) }
    }
}
