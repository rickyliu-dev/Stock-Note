package com.example.stock.feature.swing.prompt

import com.example.stock.core.domain.swing.fake.FakeSwingAccountSource
import com.example.stock.core.domain.swing.fake.FakeSwingClock
import com.example.stock.core.domain.swing.fake.FakeSwingRepository
import com.example.stock.core.domain.swing.fake.SwingTestData
import com.example.stock.core.domain.swing.fake.SwingTestData.Q4
import com.example.stock.core.domain.swing.fake.SwingTestData.SWING_ID
import com.example.stock.core.domain.swing.model.SwingAccountOpening
import com.example.stock.core.domain.swing.model.SwingAccountValues
import com.example.stock.core.domain.swing.model.SwingCashFlow
import com.example.stock.core.domain.swing.model.SwingCashFlowType
import com.example.stock.core.domain.swing.model.SwingQuarter
import com.example.stock.core.domain.swing.model.SwingRecordOwner
import com.example.stock.core.domain.swing.model.SwingSettings
import com.example.stock.core.domain.swing.usecase.AssignLegacySwingRecordsUseCase
import com.example.stock.core.domain.swing.usecase.ObserveDueSwingQuartersUseCase
import com.example.stock.core.domain.swing.usecase.PrepareSwingSettlementUseCase
import com.example.stock.core.domain.swing.usecase.SettleSwingQuarterUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDate
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** 到期詢問的時機（卡 41）：進入帳戶時問、取消後同一次進入不再問、切換帳戶回來再問 */
@OptIn(ExperimentalCoroutinesApi::class)
class SwingDuePromptViewModelTest {

    private val repository = FakeSwingRepository()
    private val source = FakeSwingAccountSource()
    private val clock = FakeSwingClock(LocalDate(2027, 1, 5))
    private lateinit var viewModel: SwingDuePromptViewModel

    @Before
    fun setUp() = runTest {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        repository.settings.value = SwingSettings(swingAccountId = SWING_ID)
        repository.saveSettlement(SwingTestData.q3Settlement)
        source.accounts.value = listOf(SwingTestData.swingAccount)
        source.snapshots = mapOf(SWING_ID to listOf(SwingAccountValues(LocalDate(2026, 12, 31), cash = 100_000L, holdings = 300_000L)))
        viewModel = SwingDuePromptViewModel(
            ObserveDueSwingQuartersUseCase(repository, source, clock, AssignLegacySwingRecordsUseCase(repository, source)),
            PrepareSwingSettlementUseCase(repository, source, clock),
            SettleSwingQuarterUseCase(repository, source, clock)
        )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `進入波段帳戶時問到期的季 金額預設等於可提領`() {
        viewModel.onAccountEntered(SWING_ID)

        val draft = viewModel.uiState.value.draft!!
        assertEquals(Q4, draft.quarter)
        assertEquals(draft.result.withdrawable.toString(), viewModel.uiState.value.amount)
    }

    @Test
    fun `進入其他帳戶時不問`() {
        viewModel.onAccountEntered(1L)

        assertNull(viewModel.uiState.value.draft)
    }

    @Test
    fun `取消後回到首頁不再問 切換到別的帳戶再回來會再問`() {
        viewModel.onAccountEntered(SWING_ID)
        viewModel.dismiss()
        assertNull(viewModel.uiState.value.draft)

        // 從其他頁面返回首頁：同一個帳戶再呼叫一次
        viewModel.onAccountEntered(SWING_ID)
        assertNull(viewModel.uiState.value.draft)

        viewModel.onAccountEntered(1L)
        viewModel.onAccountEntered(SWING_ID)
        assertEquals(Q4, viewModel.uiState.value.draft?.quarter)
    }

    @Test
    fun `確認後結算完成並記錄提領 對話框關閉`() {
        viewModel.onAccountEntered(SWING_ID)
        viewModel.setAmount("1000")

        viewModel.confirm()

        assertEquals(1_000L, repository.settlements.value.last().input.withdrawn)
        assertEquals(Q4, repository.marks.value.single().quarter)
        assertNull(viewModel.uiState.value.draft)
    }

    @Test
    fun `提領金額超過可提領時顯示錯誤 不結算`() {
        viewModel.onAccountEntered(SWING_ID)
        val tooMuch = viewModel.uiState.value.draft!!.result.withdrawable + 1

        viewModel.setAmount(tooMuch.toString())
        viewModel.confirm()

        assertEquals(1, repository.settlements.value.size)
        assertEquals("提領金額不能超過可提領 ${tooMuch - 1} 元", viewModel.uiState.value.error)
    }

    @Test
    fun `換成新帳戶 剛好也是同一季 帶入新帳戶自己的數字`() {
        val newId = 9L
        clock.date = LocalDate(2027, 4, 2)
        val q1 = SwingQuarter(2027, 1)
        repository.settlements.value = listOf(SwingTestData.q3Settlement, SwingTestData.q3Settlement.copy(quarter = Q4))
        source.openings.value = mapOf(newId to SwingAccountOpening(LocalDate(2027, 1, 4), 0L))
        source.cashFlows.value = mapOf(newId to listOf(SwingCashFlow(1, LocalDate(2027, 1, 4), SwingCashFlowType.DEPOSIT, 100_000L)))
        source.snapshots += newId to listOf(SwingAccountValues(LocalDate(2027, 3, 31), cash = 110_000L, holdings = 0L))
        viewModel.onAccountEntered(SWING_ID)
        assertEquals(SWING_ID, viewModel.uiState.value.draft?.accountId)

        repository.settings.value = SwingSettings(swingAccountId = newId)
        viewModel.onAccountEntered(newId)

        val draft = viewModel.uiState.value.draft!!
        assertEquals(newId, draft.accountId)
        assertEquals(q1, draft.quarter)
        assertEquals(0L, draft.input.startBase)
        assertEquals(5_000L, draft.input.withdrawn)

        viewModel.confirm()

        val saved = repository.settlements.value.single { it.accountId == newId }
        assertEquals(q1, saved.quarter)
        assertEquals(newId, repository.marks.value.single().accountId)
    }

    @Test
    fun `舊紀錄還沒確認是哪個帳戶時 先請使用者確認 確認後接著問到期的季`() {
        repository.settlements.value = listOf(SwingTestData.q3Settlement.copy(accountId = SwingRecordOwner.UNASSIGNED))
        viewModel.onAccountEntered(SWING_ID)
        assertTrue(viewModel.uiState.value.needsLegacyOwner)
        assertNull(viewModel.uiState.value.draft)

        repository.settlements.value = listOf(SwingTestData.q3Settlement)

        assertFalse(viewModel.uiState.value.needsLegacyOwner)
        assertEquals(Q4, viewModel.uiState.value.draft?.quarter)
    }
}
