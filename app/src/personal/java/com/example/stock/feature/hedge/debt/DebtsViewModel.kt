package com.example.stock.feature.hedge.debt

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.stock.core.domain.debt.DebtCalculator
import com.example.stock.core.domain.debt.DebtRepository
import com.example.stock.core.domain.debt.DebtType
import com.example.stock.core.domain.debt.DeleteDebtRecordUseCase
import com.example.stock.core.domain.debt.DeletePledgeCompanyUseCase
import com.example.stock.core.domain.debt.PledgeAlertPreferences
import com.example.stock.core.domain.debt.PledgeCompany
import com.example.stock.core.domain.debt.PledgeCompanyRepository
import com.example.stock.core.domain.debt.PledgeGroup
import com.example.stock.core.domain.debt.PledgeRatioMode
import com.example.stock.core.domain.debt.SaveDebtRecordUseCase
import com.example.stock.core.domain.debt.SavePledgeCompanyUseCase
import com.example.stock.core.domain.hedge.repository.HedgeClock
import com.example.stock.core.domain.hedge.repository.SpotHoldingsSource
import com.example.stock.feature.hedge.common.launchHedgeInput
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate

/** 資產頁的「負債」分頁（2026-12-18）：質押和貸款清單、新增、點一筆修改或刪除、維持率提醒線 */
@HiltViewModel
class DebtsViewModel @Inject constructor(
    repository: DebtRepository,
    companyRepository: PledgeCompanyRepository,
    spotHoldingsSource: SpotHoldingsSource,
    private val saveDebt: SaveDebtRecordUseCase,
    private val deleteDebt: DeleteDebtRecordUseCase,
    private val alertPreferences: PledgeAlertPreferences,
    private val savePledgeCompany: SavePledgeCompanyUseCase,
    private val deletePledgeCompany: DeletePledgeCompanyUseCase,
    private val clock: HedgeClock
) : ViewModel() {

    val uiState: StateFlow<DebtsUiState> = combine(
        repository.observeAll(),
        spotHoldingsSource.observeQuotePrices(),
        alertPreferences.thresholdsFlow,
        companyRepository.observeAll()
    ) { records, quotes, thresholds, companies ->
        val today = clock.today()
        val rows = records.map { DebtRow.of(it, today, quotes, thresholds) }
        val rowsById = rows.associateBy { it.record.id }
        DebtsUiState(
            isLoaded = true,
            today = today,
            pledges = PledgeGroup.groupsOf(records, quotes, today, companies)
                .map { PledgeGroupRow.of(it, rowsById, thresholds) },
            companies = companies,
            loans = rows.filter { it.record.type == DebtType.LOAN },
            totalDebt = DebtCalculator.totalDebt(records, today),
            pledgeInterest = rows.sumOf { it.pledge?.accruedInterest ?: 0L },
            monthlyOutflow = DebtCalculator.monthlyOutflow(records, today),
            thresholds = thresholds
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DebtsUiState())

    fun today(): LocalDate = clock.today()

    /** id = 0 新增，否則修改 */
    fun save(id: Long, form: DebtForm, onResult: (String?) -> Unit) {
        launchHedgeInput(onResult) { saveDebt(form.parse(id, clock.today())) }
    }

    /** 存兩條維持率提醒線（整數 %）；不合理時 onResult 收到錯誤訊息 */
    fun saveThresholds(watchText: String, topUpText: String, onResult: (String?) -> Unit) {
        launchHedgeInput(onResult) {
            alertPreferences.setThresholds(parseThresholds(watchText, topUpText))
        }
    }

    /** 這家公司的維持率要整合算還是單筆看（2026-12-23） */
    fun setRatioMode(company: PledgeCompany, mode: PledgeRatioMode) {
        launchHedgeInput(onResult = {}) { savePledgeCompany(company.copy(ratioMode = mode)) }
    }

    /** id = 0 新增，否則修改；成功時 onSaved 收到存好的公司 */
    fun saveCompany(id: Long, form: PledgeCompanyForm, onError: (String?) -> Unit, onSaved: (PledgeCompany) -> Unit) {
        var saved: PledgeCompany? = null
        launchHedgeInput(
            onResult = { error ->
                onError(error)
                saved?.let(onSaved)
            }
        ) { saved = savePledgeCompany(form.parse(id)) }
    }

    /** 還有質押時不刪，onResult 收到原因 */
    fun deleteCompany(id: Long, onResult: (String?) -> Unit) {
        launchHedgeInput(onResult) { deletePledgeCompany(id) }
    }

    fun delete(id: Long) {
        viewModelScope.launch { deleteDebt(id) }
    }
}

