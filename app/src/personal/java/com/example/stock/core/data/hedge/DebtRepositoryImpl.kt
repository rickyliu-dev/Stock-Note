package com.example.stock.core.data.hedge

import com.example.stock.core.domain.debt.BalanceCorrection
import com.example.stock.core.domain.debt.DebtRecord
import com.example.stock.core.domain.debt.DebtRepository
import com.example.stock.core.domain.debt.DebtType
import com.example.stock.core.domain.debt.InterestMethod
import com.example.stock.core.domain.debt.PrincipalChange
import com.example.stock.core.domain.debt.RateChange
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

@Singleton
class DebtRepositoryImpl @Inject constructor(
    private val dao: DebtDao
) : DebtRepository {

    override fun observeAll(): Flow<List<DebtRecord>> =
        combine(
            dao.observeAll(),
            dao.observeAllRateChanges(),
            dao.observeAllCorrections(),
            dao.observeAllCompanies(),
            dao.observeAllPrincipalChanges()
        ) { records, changes, corrections, companies, principalChanges ->
            val principalChangesByDebt = principalChanges.groupBy { it.debtId }
            val companyNames = companies.associate { it.id to it.name }
            val changesByDebt = changes.groupBy { it.debtId }
            val correctionsByDebt = corrections.groupBy { it.debtId }
            records.map { entity ->
                entity.toDomain(
                    companyName = entity.pledgeCompanyId?.let { companyNames[it] },
                    rateChanges = changesByDebt[entity.id].orEmpty().map { it.toDomain() },
                    corrections = correctionsByDebt[entity.id].orEmpty().map { it.toDomain() },
                    principalChanges = principalChangesByDebt[entity.id].orEmpty().map { it.toDomain() }
                )
            }
        }

    override suspend fun save(record: DebtRecord): Long =
        dao.save(
            record.toEntity(),
            record.rateChanges.map { it.toEntity(record.id) },
            record.balanceCorrections.map { it.toEntity(record.id) },
            record.principalChanges.map { it.toEntity(record.id) }
        )

    override suspend fun delete(id: Long) {
        dao.delete(id)
    }
}

private fun DebtRecordEntity.toDomain(
    companyName: String?,
    rateChanges: List<RateChange>,
    corrections: List<BalanceCorrection>,
    principalChanges: List<PrincipalChange>
) = DebtRecord(
    id = id,
    // 看不懂的種類當貸款（不會發生，保險用）
    type = DebtType.entries.firstOrNull { it.name == type } ?: DebtType.LOAN,
    // 質押用公司現在的名稱，公司改名後每一筆都跟著變
    name = companyName ?: name,
    principal = principal,
    annualRatePpm = annualRatePpm,
    startDate = parseStoredDate(startDate),
    termMonths = termMonths,
    monthlyPayment = monthlyPayment,
    pledgedSymbol = pledgedSymbol,
    pledgedShares = pledgedShares,
    note = note,
    rateChanges = rateChanges.sortedBy { it.effectiveDate },
    balanceCorrections = corrections.sortedBy { it.date },
    // 看不懂的算法當每月固定（不會發生，保險用）
    interestMethod = InterestMethod.entries.firstOrNull { it.name == interestMethod } ?: InterestMethod.MONTHLY,
    pledgeCompanyId = pledgeCompanyId,
    principalChanges = principalChanges.sortedBy { it.date }
)

private fun DebtRecord.toEntity() = DebtRecordEntity(
    id = id,
    type = type.name,
    name = name,
    principal = principal,
    annualRatePpm = annualRatePpm,
    startDate = startDate.toString(),
    termMonths = termMonths,
    monthlyPayment = monthlyPayment,
    pledgedSymbol = pledgedSymbol,
    pledgedShares = pledgedShares,
    note = note,
    interestMethod = interestMethod.name,
    pledgeCompanyId = pledgeCompanyId
)

private fun LoanRateChangeEntity.toDomain() = RateChange(
    effectiveDate = parseStoredDate(effectiveDate),
    annualRatePpm = annualRatePpm,
    monthlyPayment = monthlyPayment
)

/** debtId 存檔時由 DebtDao.save 換成真正的 id */
private fun RateChange.toEntity(debtId: Long) = LoanRateChangeEntity(
    debtId = debtId,
    effectiveDate = effectiveDate.toString(),
    annualRatePpm = annualRatePpm,
    monthlyPayment = monthlyPayment
)

private fun LoanBalanceCorrectionEntity.toDomain() = BalanceCorrection(
    date = parseStoredDate(date),
    balance = balance
)

/** debtId 存檔時由 DebtDao.save 換成真正的 id */
private fun BalanceCorrection.toEntity(debtId: Long) = LoanBalanceCorrectionEntity(
    debtId = debtId,
    date = date.toString(),
    balance = balance
)

private fun PledgePrincipalChangeEntity.toDomain() = PrincipalChange(
    date = parseStoredDate(date),
    before = before
)

/** debtId 存檔時由 DebtDao.save 換成真正的 id */
private fun PrincipalChange.toEntity(debtId: Long) = PledgePrincipalChangeEntity(
    debtId = debtId,
    date = date.toString(),
    before = before
)
