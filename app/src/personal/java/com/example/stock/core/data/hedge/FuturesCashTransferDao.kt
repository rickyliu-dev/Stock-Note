package com.example.stock.core.data.hedge

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface FuturesCashTransferDao {

    /** 最新的在最前面 */
    @Query("SELECT * FROM futures_cash_transfer ORDER BY date DESC, id DESC")
    fun observeAll(): Flow<List<FuturesCashTransferEntity>>

    @Query("SELECT * FROM futures_cash_transfer WHERE id = :id")
    suspend fun getById(id: Long): FuturesCashTransferEntity?

    @Insert
    suspend fun insert(transfer: FuturesCashTransferEntity): Long

    @Update
    suspend fun update(transfer: FuturesCashTransferEntity)

    @Query("DELETE FROM futures_cash_transfer WHERE id = :id")
    suspend fun deleteById(id: Long)
}
