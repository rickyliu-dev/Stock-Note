package com.example.stock.core.data.hedge

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface FuturesQuoteDao {

    @Query("SELECT * FROM futures_quote ORDER BY contractCode, contractMonth")
    fun observeAll(): Flow<List<FuturesQuoteEntity>>

    /** 同一個契約月份再抓到就覆蓋 */
    @Upsert
    suspend fun upsertAll(quotes: List<FuturesQuoteEntity>)
}
