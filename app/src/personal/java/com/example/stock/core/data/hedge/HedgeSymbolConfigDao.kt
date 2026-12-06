package com.example.stock.core.data.hedge

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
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

    @Query("DELETE FROM hedge_symbol_config WHERE accountId = :accountId AND symbol IN (:symbols)")
    suspend fun deleteSymbols(accountId: Long, symbols: List<String>)

    /** 刪掉同帳戶的 removeSymbols 再寫入 config，同一個交易完成（雜項 19：代號衝突選好保留哪一筆後） */
    @Transaction
    suspend fun replace(accountId: Long, removeSymbols: List<String>, config: HedgeSymbolConfigEntity) {
        deleteSymbols(accountId, removeSymbols)
        upsert(config)
    }
}
