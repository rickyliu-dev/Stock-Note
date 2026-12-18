package com.example.stock.core.data.hedge

import com.example.stock.core.domain.debt.DebtRecord
import com.example.stock.core.domain.debt.DebtRepository
import com.example.stock.core.domain.debt.DebtType
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Singleton
class DebtRepositoryImpl @Inject constructor(
    private val dao: DebtDao
) : DebtRepository {

    override fun observeAll(): Flow<List<DebtRecord>> =
        dao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun save(record: DebtRecord): Long {
        val entity = record.toEntity()
        return if (record.id == 0L) {
            dao.insert(entity)
        } else {
            dao.update(entity)
            record.id
        }
    }

    override suspend fun delete(id: Long) {
        dao.delete(id)
    }
}

private fun DebtRecordEntity.toDomain() = DebtRecord(
    id = id,
    // 看不懂的種類當貸款（不會發生，保險用）
    type = DebtType.entries.firstOrNull { it.name == type } ?: DebtType.LOAN,
    name = name,
    principal = principal,
    annualRateBp = annualRateBp,
    startDate = parseStoredDate(startDate),
    termMonths = termMonths,
    monthlyPayment = monthlyPayment,
    pledgedSymbol = pledgedSymbol,
    pledgedShares = pledgedShares,
    note = note
)

private fun DebtRecord.toEntity() = DebtRecordEntity(
    id = id,
    type = type.name,
    name = name,
    principal = principal,
    annualRateBp = annualRateBp,
    startDate = startDate.toString(),
    termMonths = termMonths,
    monthlyPayment = monthlyPayment,
    pledgedSymbol = pledgedSymbol,
    pledgedShares = pledgedShares,
    note = note
)
