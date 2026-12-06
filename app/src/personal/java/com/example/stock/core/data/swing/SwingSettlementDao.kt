package com.example.stock.core.data.swing

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
abstract class SwingSettlementDao {

    /** 由舊到新 */
    @Query("SELECT * FROM swing_settlement ORDER BY year, quarter")
    abstract fun observeAll(): Flow<List<SwingSettlementEntity>>

    @Query("SELECT * FROM swing_settlement_allocation ORDER BY year, quarter, sortOrder")
    abstract fun observeAllAllocations(): Flow<List<SwingSettlementAllocationEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    protected abstract suspend fun upsertSettlement(settlement: SwingSettlementEntity)

    @Insert
    protected abstract suspend fun insertAllocations(allocations: List<SwingSettlementAllocationEntity>)

    @Query("DELETE FROM swing_settlement WHERE year = :year AND quarter = :quarter")
    protected abstract suspend fun deleteSettlement(year: Int, quarter: Int)

    @Query("DELETE FROM swing_settlement_allocation WHERE year = :year AND quarter = :quarter")
    protected abstract suspend fun deleteAllocations(year: Int, quarter: Int)

    /** 新增或修改一季：結算與分配明細一起換掉 */
    @Transaction
    open suspend fun save(settlement: SwingSettlementEntity, allocations: List<SwingSettlementAllocationEntity>) {
        upsertSettlement(settlement)
        deleteAllocations(settlement.year, settlement.quarter)
        insertAllocations(allocations)
    }

    /** 刪除一季（只允許最後一季，由 UseCase 檢查）：分配明細一併刪除 */
    @Transaction
    open suspend fun delete(year: Int, quarter: Int) {
        deleteAllocations(year, quarter)
        deleteSettlement(year, quarter)
    }
}
