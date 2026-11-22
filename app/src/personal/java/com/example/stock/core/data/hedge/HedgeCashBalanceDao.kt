package com.example.stock.core.data.hedge

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface HedgeCashBalanceDao {

    /** 固定只有一列（id = 1）；還沒輸入過時回傳 null */
    @Query("SELECT * FROM hedge_cash_balance WHERE id = 1")
    fun observe(): Flow<HedgeCashBalanceEntity?>

    @Upsert
    suspend fun upsert(balance: HedgeCashBalanceEntity)
}
