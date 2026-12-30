package com.example.stock.core.data.swing

import com.example.stock.core.domain.swing.model.SwingAllocationBucket
import com.example.stock.core.domain.swing.model.SwingAllocationLine
import com.example.stock.core.domain.swing.model.SwingDebtRepayment
import com.example.stock.core.domain.swing.model.SwingQuarter
import com.example.stock.core.domain.swing.model.SwingSettings
import com.example.stock.core.domain.swing.model.SwingSettlement
import com.example.stock.core.domain.swing.model.SwingSettlementInput
import com.example.stock.core.domain.swing.model.SwingWithdrawalMark
import com.example.stock.core.domain.swing.repository.SwingRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.datetime.LocalDate

@Singleton
class SwingRepositoryImpl @Inject constructor(
    private val configDao: SwingConfigDao,
    private val bucketDao: SwingAllocationBucketDao,
    private val settlementDao: SwingSettlementDao,
    private val markDao: SwingWithdrawalMarkDao,
    private val debtRepaymentDao: SwingDebtRepaymentDao
) : SwingRepository {

    override fun observeSettings(): Flow<SwingSettings> = configDao.observe().map { entity ->
        entity?.let { SwingSettings(it.swingAccountId, it.profitShareBp, it.cashCapBp) } ?: SwingSettings()
    }

    override suspend fun saveSettings(settings: SwingSettings) {
        configDao.upsert(
            SwingConfigEntity(
                swingAccountId = settings.swingAccountId,
                profitShareBp = settings.profitShareBp,
                cashCapBp = settings.cashCapBp
            )
        )
    }

    override fun observeBuckets(): Flow<List<SwingAllocationBucket>> = bucketDao.observeAll()
        .onStart { bucketDao.insertDefaultsIfEmpty(SwingAllocationBucket.DEFAULTS.map { it.toEntity() }) }
        .map { list -> list.map { SwingAllocationBucket(it.id, it.name, it.ratioBp, it.sortOrder) } }

    override suspend fun saveBuckets(buckets: List<SwingAllocationBucket>) {
        // id 交給資料庫重新產生：項目是整份換掉，沒有其他表參照 id
        bucketDao.replaceAll(buckets.map { it.copy(id = 0L).toEntity() })
    }

    override fun observeSettlements(): Flow<List<SwingSettlement>> = combine(
        settlementDao.observeAll(),
        settlementDao.observeAllAllocations()
    ) { settlements, allocations ->
        val allocationsByQuarter = allocations.groupBy { Triple(it.accountId, it.year, it.quarter) }
        settlements.map { it.toModel(allocationsByQuarter[Triple(it.accountId, it.year, it.quarter)].orEmpty()) }
    }

    override suspend fun saveSettlement(settlement: SwingSettlement) {
        val quarter = settlement.quarter
        settlementDao.save(
            settlement.toEntity(),
            settlement.allocations.map {
                SwingSettlementAllocationEntity(
                    settlement.accountId, quarter.year, quarter.quarter, it.sortOrder, it.name, it.ratioBp, it.amount
                )
            }
        )
    }

    override suspend fun deleteSettlement(accountId: Long, quarter: SwingQuarter) {
        settlementDao.delete(accountId, quarter.year, quarter.quarter)
    }

    override fun observeWithdrawalMarks(): Flow<List<SwingWithdrawalMark>> =
        markDao.observeAll().map { list -> list.map { it.toModel() } }

    override suspend fun findWithdrawalMarks(accountId: Long, quarter: SwingQuarter): List<SwingWithdrawalMark> =
        markDao.findByQuarter(accountId, quarter.year, quarter.quarter).map { it.toModel() }

    override suspend fun addWithdrawalMark(mark: SwingWithdrawalMark) {
        markDao.insert(SwingWithdrawalMarkEntity(mark.transactionId, mark.quarter.year, mark.quarter.quarter, mark.accountId))
    }

    override suspend fun deleteWithdrawalMarks(accountId: Long, quarter: SwingQuarter) {
        markDao.deleteByQuarter(accountId, quarter.year, quarter.quarter)
    }

    override fun observeDebtRepayments(): Flow<List<SwingDebtRepayment>> =
        debtRepaymentDao.observeAll().map { list ->
            list.map {
                SwingDebtRepayment(
                    id = it.id,
                    accountId = it.accountId,
                    date = LocalDate.parse(it.date),
                    amount = it.amount,
                    transactionId = it.transactionId,
                    createdCoreWithdrawal = it.createdCoreWithdrawal,
                    note = it.note
                )
            }
        }

    override suspend fun addDebtRepayment(repayment: SwingDebtRepayment): Long =
        debtRepaymentDao.insert(
            SwingDebtRepaymentEntity(
                date = repayment.date.toString(),
                amount = repayment.amount,
                transactionId = repayment.transactionId,
                createdCoreWithdrawal = repayment.createdCoreWithdrawal,
                note = repayment.note.trim(),
                accountId = repayment.accountId
            )
        )

    override suspend fun deleteDebtRepayment(id: Long) {
        debtRepaymentDao.delete(id)
    }

    // 三張表分開更新：結算放最後，中途失敗時下次打開還會再歸一次（已經歸好的不會重複改）
    override suspend fun assignLegacyRecords(accountId: Long) {
        markDao.assignLegacy(accountId)
        debtRepaymentDao.assignLegacy(accountId)
        settlementDao.assignLegacy(accountId)
    }

    private fun SwingAllocationBucket.toEntity() =
        SwingAllocationBucketEntity(id = id, name = name.trim(), ratioBp = ratioBp, sortOrder = sortOrder)

    private fun SwingWithdrawalMarkEntity.toModel() =
        SwingWithdrawalMark(transactionId, accountId, SwingQuarter(year, quarter))

    private fun SwingSettlement.toEntity() = SwingSettlementEntity(
        accountId = accountId,
        year = quarter.year,
        quarter = quarter.quarter,
        startBase = input.startBase,
        newCapital = input.newCapital,
        carriedDebt = input.carriedDebt,
        endCash = input.endCash,
        endHoldings = input.endHoldings,
        withdrawn = input.withdrawn,
        profitShareBp = input.profitShareBp,
        cashCapBp = input.cashCapBp,
        benchmarkStartPriceTimes100 = benchmarkStartPriceTimes100,
        benchmarkEndPriceTimes100 = benchmarkEndPriceTimes100,
        settledDate = settledDate.toString()
    )

    private fun SwingSettlementEntity.toModel(allocations: List<SwingSettlementAllocationEntity>) = SwingSettlement(
        accountId = accountId,
        quarter = SwingQuarter(year, quarter),
        input = SwingSettlementInput(
            startBase = startBase,
            newCapital = newCapital,
            carriedDebt = carriedDebt,
            endCash = endCash,
            endHoldings = endHoldings,
            withdrawn = withdrawn,
            profitShareBp = profitShareBp,
            cashCapBp = cashCapBp
        ),
        benchmarkStartPriceTimes100 = benchmarkStartPriceTimes100,
        benchmarkEndPriceTimes100 = benchmarkEndPriceTimes100,
        settledDate = LocalDate.parse(settledDate),
        allocations = allocations.sortedBy { it.sortOrder }
            .map { SwingAllocationLine(it.name, it.ratioBp, it.sortOrder, it.amount) }
    )
}
