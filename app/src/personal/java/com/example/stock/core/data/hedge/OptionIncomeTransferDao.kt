package com.example.stock.core.data.hedge

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface OptionIncomeTransferDao {

    /** 最新的在最前面 */
    @Query("SELECT * FROM option_income_transfer ORDER BY date DESC, id DESC")
    fun observeAll(): Flow<List<OptionIncomeTransferEntity>>

    @Query("SELECT * FROM option_income_transfer WHERE id = :id")
    suspend fun getById(id: Long): OptionIncomeTransferEntity?

    @Insert
    suspend fun insert(transfer: OptionIncomeTransferEntity): Long

    @Query("SELECT * FROM option_income_transfer WHERE futuresTransferId = :futuresTransferId")
    suspend fun getByFuturesTransferId(futuresTransferId: Long): List<OptionIncomeTransferEntity>

    @Update
    suspend fun update(transfer: OptionIncomeTransferEntity)

    @Query("DELETE FROM option_income_transfer WHERE id = :id")
    suspend fun deleteById(id: Long)
}
