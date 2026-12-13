package com.example.stock.core.domain.swing.fake

import com.example.stock.core.domain.swing.model.SwingAllocationBucket
import com.example.stock.core.domain.swing.model.SwingDebtRepayment
import com.example.stock.core.domain.swing.model.SwingQuarter
import com.example.stock.core.domain.swing.model.SwingSettings
import com.example.stock.core.domain.swing.model.SwingSettlement
import com.example.stock.core.domain.swing.model.SwingWithdrawalMark
import com.example.stock.core.domain.swing.repository.SwingRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

class FakeSwingRepository : SwingRepository {
    val settings = MutableStateFlow(SwingSettings())
    val buckets = MutableStateFlow(SwingAllocationBucket.DEFAULTS)
    val settlements = MutableStateFlow<List<SwingSettlement>>(emptyList())
    val marks = MutableStateFlow<List<SwingWithdrawalMark>>(emptyList())
    val repayments = MutableStateFlow<List<SwingDebtRepayment>>(emptyList())
    var failAddRepayment = false
    private var nextRepaymentId = 1L

    override fun observeSettings(): Flow<SwingSettings> = settings

    override suspend fun saveSettings(settings: SwingSettings) {
        this.settings.value = settings
    }

    override fun observeBuckets(): Flow<List<SwingAllocationBucket>> = buckets

    override suspend fun saveBuckets(buckets: List<SwingAllocationBucket>) {
        this.buckets.value = buckets
    }

    override fun observeSettlements(): Flow<List<SwingSettlement>> = settlements

    override suspend fun saveSettlement(settlement: SwingSettlement) {
        settlements.value = (settlements.value.filter { it.quarter != settlement.quarter } + settlement).sortedBy { it.quarter }
    }

    override suspend fun deleteSettlement(quarter: SwingQuarter) {
        settlements.value = settlements.value.filter { it.quarter != quarter }
    }

    override fun observeWithdrawalMarks(): Flow<List<SwingWithdrawalMark>> = marks

    override suspend fun findWithdrawalMarks(quarter: SwingQuarter): List<SwingWithdrawalMark> =
        marks.value.filter { it.quarter == quarter }

    override suspend fun addWithdrawalMark(mark: SwingWithdrawalMark) {
        marks.value = marks.value.filter { it.transactionId != mark.transactionId } + mark
    }

    override suspend fun deleteWithdrawalMarks(quarter: SwingQuarter) {
        marks.value = marks.value.filter { it.quarter != quarter }
    }

    override fun observeDebtRepayments(): Flow<List<SwingDebtRepayment>> = repayments

    override suspend fun addDebtRepayment(repayment: SwingDebtRepayment): Long {
        if (failAddRepayment) throw IllegalStateException("寫入失敗")
        val id = nextRepaymentId++
        repayments.value = (repayments.value + repayment.copy(id = id)).sortedBy { it.date }
        return id
    }

    override suspend fun deleteDebtRepayment(id: Long) {
        repayments.value = repayments.value.filter { it.id != id }
    }
}
