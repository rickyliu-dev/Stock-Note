package com.example.stock.core.data.hedge

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface FuturesManualPriceDao {

    @Query("SELECT * FROM futures_manual_price ORDER BY contractCode, contractMonth")
    fun observeAll(): Flow<List<FuturesManualPriceEntity>>

    @Upsert
    suspend fun upsert(price: FuturesManualPriceEntity)

    @Query("DELETE FROM futures_manual_price WHERE contractCode = :contractCode AND contractMonth = :contractMonth")
    suspend fun delete(contractCode: String, contractMonth: String)
}
