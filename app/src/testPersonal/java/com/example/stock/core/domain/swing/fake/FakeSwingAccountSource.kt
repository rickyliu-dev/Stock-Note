package com.example.stock.core.domain.swing.fake

import com.example.stock.core.domain.swing.model.SwingAccount
import com.example.stock.core.domain.swing.model.SwingAccountOpening
import com.example.stock.core.domain.swing.model.SwingAccountValues
import com.example.stock.core.domain.swing.model.SwingCashFlow
import com.example.stock.core.domain.swing.model.SwingCashFlowType
import com.example.stock.core.domain.swing.model.SwingSellCost
import com.example.stock.core.domain.swing.repository.SwingAccountSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.datetime.LocalDate

class FakeSwingAccountSource : SwingAccountSource {
    val accounts = MutableStateFlow<List<SwingAccount>>(emptyList())
    /** 帳戶 id → 入金／出金 */
    val cashFlows = MutableStateFlow<Map<Long, List<SwingCashFlow>>>(emptyMap())
    /** 帳戶 id → 從哪天、用多少錢開始 */
    val openings = MutableStateFlow<Map<Long, SwingAccountOpening>>(emptyMap())
    val currentValues = MutableStateFlow<Map<Long, SwingAccountValues>>(emptyMap())
    /** 帳戶 id → 快照（日期升冪） */
    var snapshots: Map<Long, List<SwingAccountValues>> = emptyMap()
    /** 日期 → 0050 收盤 ×100 */
    var benchmarkCloses: Map<LocalDate, Long> = emptyMap()
    var failAddWithdrawal = false
    val notes = mutableListOf<String>()
    private var nextTransactionId = 1_000L

    override fun observeAccounts(): Flow<List<SwingAccount>> = accounts

    override fun observeCashFlows(accountId: Long): Flow<List<SwingCashFlow>> =
        cashFlows.map { it[accountId].orEmpty() }

    override fun observeCurrentValues(accountId: Long): Flow<SwingAccountValues?> = currentValues.map { it[accountId] }

    override fun observeOpening(accountId: Long): Flow<SwingAccountOpening?> = openings.map { it[accountId] }

    override suspend fun snapshotOnOrBefore(accountId: Long, date: LocalDate): SwingAccountValues? =
        valuesOnOrBefore(accountId, date)?.copy(sellCost = SwingSellCost.NONE)

    override suspend fun valuesOnOrBefore(accountId: Long, date: LocalDate): SwingAccountValues? =
        snapshots[accountId].orEmpty().filter { it.date <= date }.maxByOrNull { it.date }

    override suspend fun benchmarkCloseOnOrBefore(date: LocalDate): Long? =
        benchmarkCloses.filterKeys { it <= date }.maxByOrNull { it.key }?.value

    override suspend fun addWithdrawal(accountId: Long, date: LocalDate, amount: Long, note: String): Long {
        if (failAddWithdrawal) throw IllegalStateException("寫入失敗")
        val id = nextTransactionId++
        notes += note
        cashFlows.value = cashFlows.value + (accountId to cashFlows.value[accountId].orEmpty() +
            SwingCashFlow(id, date, SwingCashFlowType.WITHDRAW, amount))
        return id
    }

    override suspend fun deleteTransaction(transactionId: Long) {
        cashFlows.value = cashFlows.value.mapValues { (_, flows) -> flows.filter { it.transactionId != transactionId } }
    }
}
