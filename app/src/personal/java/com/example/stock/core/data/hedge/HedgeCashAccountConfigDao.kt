package com.example.stock.core.data.hedge

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface HedgeCashAccountConfigDao {

    @Query("SELECT * FROM hedge_cash_account_config ORDER BY accountId")
    fun observeAll(): Flow<List<HedgeCashAccountConfigEntity>>

    @Upsert
    suspend fun upsert(config: HedgeCashAccountConfigEntity)

    /** 核心刪除帳戶後由 HedgeAccountDeletionHook 呼叫 */
    @Query("DELETE FROM hedge_cash_account_config WHERE accountId = :accountId")
    suspend fun deleteByAccount(accountId: Long)
}
