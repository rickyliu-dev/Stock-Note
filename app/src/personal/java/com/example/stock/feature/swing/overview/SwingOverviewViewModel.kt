package com.example.stock.feature.swing.overview

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.stock.core.domain.swing.calc.SwingQuarterCalendar
import com.example.stock.core.domain.swing.model.SwingQuarter
import com.example.stock.core.domain.swing.repository.SwingClock
import com.example.stock.core.domain.swing.usecase.AssignLegacySwingRecordsUseCase
import com.example.stock.core.domain.swing.usecase.DeleteLastSwingSettlementUseCase
import com.example.stock.core.domain.swing.usecase.DeleteSwingDebtRepaymentUseCase
import com.example.stock.core.domain.swing.usecase.ObserveSwingOverviewUseCase
import com.example.stock.core.domain.swing.usecase.RecordSwingDebtRepaymentUseCase
import com.example.stock.feature.swing.common.SwingInputParser
import com.example.stock.feature.swing.common.launchSwingInput
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.datetime.LocalDate

@HiltViewModel
class SwingOverviewViewModel @Inject constructor(
    observeOverview: ObserveSwingOverviewUseCase,
    private val deleteLastSettlement: DeleteLastSwingSettlementUseCase,
    private val recordDebtRepayment: RecordSwingDebtRepaymentUseCase,
    private val deleteDebtRepayment: DeleteSwingDebtRepaymentUseCase,
    private val assignLegacyRecords: AssignLegacySwingRecordsUseCase,
    private val clock: SwingClock
) : ViewModel() {

    private val latestEnded = SwingQuarterCalendar.previous(SwingQuarterCalendar.quarterOf(clock.today()))
    private val firstQuarter = MutableStateFlow(latestEnded)
    /** 使用者點了哪個帳戶來看；null = 看目前的波段帳戶 */
    private val viewAccountId = MutableStateFlow<Long?>(null)

    val uiState: StateFlow<SwingOverviewUiState> = combine(observeOverview(viewAccountId), firstQuarter) { overview, first ->
        SwingOverviewUiState(overview = overview, firstQuarter = first)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SwingOverviewUiState())

    fun viewAccount(accountId: Long) {
        viewAccountId.value = accountId
    }

    /** 確認舊的結算紀錄是哪個帳戶的（2026-12-30） */
    fun assignLegacy(accountId: Long, onResult: (String?) -> Unit) {
        launchSwingInput(onResult) {
            assignLegacyRecords(accountId)
            viewAccountId.value = null
        }
    }

    /** 補登第一季：往前一季，最早到帳戶開始的那一季 */
    fun previousFirstQuarter() {
        val previous = SwingQuarterCalendar.previous(firstQuarter.value)
        val start = uiState.value.overview?.startQuarter
        if (start == null || previous >= start) firstQuarter.value = previous
    }

    /** 補登第一季：往後一季，最多到最近一個已結束的季 */
    fun nextFirstQuarter() {
        val next = SwingQuarterCalendar.next(firstQuarter.value)
        if (next <= latestEnded) firstQuarter.value = next
    }

    fun deleteLast(accountId: Long, quarter: SwingQuarter, onResult: (String?) -> Unit) {
        launchSwingInput(onResult) { deleteLastSettlement(accountId, quarter) }
    }

    /** 償還欠帳對話框的預設日期 */
    fun today(): LocalDate = clock.today()

    /** 償還欠帳，同時在核心記一筆出金（雜項 28） */
    fun recordRepayment(date: LocalDate, amountText: String, note: String, onResult: (String?) -> Unit) {
        launchSwingInput(onResult) {
            recordDebtRepayment.recordNew(date, SwingInputParser.money(amountText, "償還金額"), note)
        }
    }

    /** 把核心已有的出金記成償還欠帳（雜項 28） */
    fun linkRepayment(transactionId: Long, note: String, onResult: (String?) -> Unit) {
        launchSwingInput(onResult) { recordDebtRepayment.linkExisting(transactionId, note) }
    }

    fun deleteRepayment(id: Long, onResult: (String?) -> Unit) {
        launchSwingInput(onResult) { deleteDebtRepayment(id) }
    }
}
