package com.example.stock.core.data.hedge

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface HedgeSymbolConfigDao {

    @Query("SELECT * FROM hedge_symbol_config WHERE accountId = :accountId ORDER BY symbol")
    fun getConfigsByAccount(accountId: Long): Flow<List<HedgeSymbolConfigEntity>>

    /** 所有帳戶的設定（避險基礎跨帳戶加總時用） */
    @Query("SELECT * FROM hedge_symbol_config ORDER BY accountId, symbol")
    fun getAllConfigs(): Flow<List<HedgeSymbolConfigEntity>>

    @Upsert
    suspend fun upsert(config: HedgeSymbolConfigEntity)

    /** 刪除某帳戶的全部設定（核心刪除帳戶後由 HedgeAccountDeletionHook 呼叫） */
    @Query("DELETE FROM hedge_symbol_config WHERE accountId = :accountId")
    suspend fun deleteByAccount(accountId: Long)

    @Query("DELETE FROM hedge_symbol_config WHERE accountId = :accountId AND symbol = :symbol")
    suspend fun delete(accountId: Long, symbol: String)
}
