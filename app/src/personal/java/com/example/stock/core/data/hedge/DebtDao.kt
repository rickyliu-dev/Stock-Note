package com.example.stock.core.data.hedge

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
abstract class DebtDao {

    /** 質押在前、貸款在後，各自照開始日排 */
    @Query("SELECT * FROM debt_record ORDER BY type DESC, startDate ASC, id ASC")
    abstract fun observeAll(): Flow<List<DebtRecordEntity>>

    /** 全部貸款的利率調整，照生效日排（2026-12-20） */
    @Query("SELECT * FROM loan_rate_change ORDER BY debtId ASC, effectiveDate ASC, id ASC")
    abstract fun observeAllRateChanges(): Flow<List<LoanRateChangeEntity>>

    /** 全部貸款的剩餘本金校正，照日期排（2026-12-22） */
    @Query("SELECT * FROM loan_balance_correction ORDER BY debtId ASC, date ASC, id ASC")
    abstract fun observeAllCorrections(): Flow<List<LoanBalanceCorrectionEntity>>

    /** 質押公司，照新增順序（2026-12-23） */
    @Query("SELECT * FROM pledge_company ORDER BY id ASC")
    abstract fun observeAllCompanies(): Flow<List<PledgeCompanyEntity>>

    @Insert
    abstract suspend fun insertCompany(entity: PledgeCompanyEntity): Long

    @Update
    abstract suspend fun updateCompany(entity: PledgeCompanyEntity)

    /** 下面沒有質押才刪；回傳刪了幾列（0 = 還有質押，沒刪） */
    @Query("DELETE FROM pledge_company WHERE id = :id AND NOT EXISTS (SELECT 1 FROM debt_record WHERE pledgeCompanyId = :id)")
    abstract suspend fun deleteCompanyIfEmpty(id: Long): Int

    /** 搬 v34 的「單筆」設定用 */
    @Query("UPDATE pledge_company SET ratioMode = 'SEPARATE' WHERE id IN (:ids)")
    abstract suspend fun setCompaniesSeparate(ids: List<Long>)

    @Insert
    protected abstract suspend fun insertRecord(entity: DebtRecordEntity): Long

    @Update
    protected abstract suspend fun updateRecord(entity: DebtRecordEntity)

    /** 全部質押的還款、再借紀錄，照日期排（2026-12-24） */
    @Query("SELECT * FROM pledge_principal_change ORDER BY debtId ASC, date ASC, id ASC")
    abstract fun observeAllPrincipalChanges(): Flow<List<PledgePrincipalChangeEntity>>

    @Insert
    protected abstract suspend fun insertPrincipalChanges(changes: List<PledgePrincipalChangeEntity>)

    @Query("DELETE FROM pledge_principal_change WHERE debtId = :debtId")
    protected abstract suspend fun deletePrincipalChanges(debtId: Long)

    @Insert
    protected abstract suspend fun insertRateChanges(changes: List<LoanRateChangeEntity>)

    @Insert
    protected abstract suspend fun insertCorrections(corrections: List<LoanBalanceCorrectionEntity>)

    @Query("DELETE FROM loan_balance_correction WHERE debtId = :debtId")
    protected abstract suspend fun deleteCorrections(debtId: Long)

    @Query("DELETE FROM debt_record WHERE id = :id")
    protected abstract suspend fun deleteRecord(id: Long)

    @Query("DELETE FROM loan_rate_change WHERE debtId = :debtId")
    protected abstract suspend fun deleteRateChanges(debtId: Long)

    /** 新增（id = 0）或修改一筆負債，利率調整、校正、還款再借整批換掉；回傳 id */
    @Transaction
    open suspend fun save(
        entity: DebtRecordEntity,
        rateChanges: List<LoanRateChangeEntity>,
        corrections: List<LoanBalanceCorrectionEntity>,
        principalChanges: List<PledgePrincipalChangeEntity>
    ): Long {
        val id = if (entity.id == 0L) {
            insertRecord(entity)
        } else {
            updateRecord(entity)
            entity.id
        }
        deleteRateChanges(id)
        insertRateChanges(rateChanges.map { it.copy(id = 0L, debtId = id) })
        deleteCorrections(id)
        insertCorrections(corrections.map { it.copy(id = 0L, debtId = id) })
        deletePrincipalChanges(id)
        insertPrincipalChanges(principalChanges.map { it.copy(id = 0L, debtId = id) })
        return id
    }

    /** 刪除一筆負債和它的利率調整、校正、還款再借紀錄 */
    @Transaction
    open suspend fun delete(id: Long) {
        deleteRateChanges(id)
        deleteCorrections(id)
        deletePrincipalChanges(id)
        deleteRecord(id)
    }
}
