package com.example.stock.core.data.swing

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
abstract class SwingSettlementDao {

    /** 所有帳戶的結算，每個帳戶各自由舊到新 */
    @Query("SELECT * FROM swing_settlement ORDER BY accountId, year, quarter")
    abstract fun observeAll(): Flow<List<SwingSettlementEntity>>

    @Query("SELECT * FROM swing_settlement_allocation ORDER BY accountId, year, quarter, sortOrder")
    abstract fun observeAllAllocations(): Flow<List<SwingSettlementAllocationEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    protected abstract suspend fun upsertSettlement(settlement: SwingSettlementEntity)

    @Insert
    protected abstract suspend fun insertAllocations(allocations: List<SwingSettlementAllocationEntity>)

    @Query("DELETE FROM swing_settlement WHERE accountId = :accountId AND year = :year AND quarter = :quarter")
    protected abstract suspend fun deleteSettlement(accountId: Long, year: Int, quarter: Int)

    @Query("DELETE FROM swing_settlement_allocation WHERE accountId = :accountId AND year = :year AND quarter = :quarter")
    protected abstract suspend fun deleteAllocations(accountId: Long, year: Int, quarter: Int)

    /** 新增或修改一季：結算與分配明細一起換掉 */
    @Transaction
    open suspend fun save(settlement: SwingSettlementEntity, allocations: List<SwingSettlementAllocationEntity>) {
        upsertSettlement(settlement)
        deleteAllocations(settlement.accountId, settlement.year, settlement.quarter)
        insertAllocations(allocations)
    }

    /** 刪除一季（只允許最後一季，由 UseCase 檢查）：分配明細一併刪除 */
    @Transaction
    open suspend fun delete(accountId: Long, year: Int, quarter: Int) {
        deleteAllocations(accountId, year, quarter)
        deleteSettlement(accountId, year, quarter)
    }

    @Query("UPDATE swing_settlement SET accountId = :accountId WHERE accountId = 0")
    protected abstract suspend fun assignLegacySettlements(accountId: Long)

    @Query("UPDATE swing_settlement_allocation SET accountId = :accountId WHERE accountId = 0")
    protected abstract suspend fun assignLegacyAllocations(accountId: Long)

    /** 還沒確認帳戶的舊結算（0）歸給某個帳戶，分配明細跟著走；其他欄位都不動 */
    @Transaction
    open suspend fun assignLegacy(accountId: Long) {
        assignLegacyAllocations(accountId)
        assignLegacySettlements(accountId)
    }
}
