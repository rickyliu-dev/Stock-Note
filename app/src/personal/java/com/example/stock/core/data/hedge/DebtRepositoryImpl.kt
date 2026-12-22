package com.example.stock.core.data.hedge

import com.example.stock.core.domain.debt.DebtRecord
import com.example.stock.core.domain.debt.DebtRepository
import com.example.stock.core.domain.debt.DebtType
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
        combine(dao.observeAll(), dao.observeAllRateChanges()) { records, changes ->
            val changesByDebt = changes.groupBy { it.debtId }
            records.map { entity ->
                entity.toDomain(changesByDebt[entity.id].orEmpty().map { it.toDomain() })
            }
        }

    override suspend fun save(record: DebtRecord): Long =
        dao.save(record.toEntity(), record.rateChanges.map { it.toEntity(record.id) })

    override suspend fun delete(id: Long) {
        dao.delete(id)
    }
}

private fun DebtRecordEntity.toDomain(rateChanges: List<RateChange>) = DebtRecord(
    id = id,
    // 看不懂的種類當貸款（不會發生，保險用）
    type = DebtType.entries.firstOrNull { it.name == type } ?: DebtType.LOAN,
    name = name,
    principal = principal,
    annualRatePpm = annualRatePpm,
    startDate = parseStoredDate(startDate),
    termMonths = termMonths,
    monthlyPayment = monthlyPayment,
    pledgedSymbol = pledgedSymbol,
    pledgedShares = pledgedShares,
    note = note,
    rateChanges = rateChanges.sortedBy { it.effectiveDate }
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
    note = note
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
