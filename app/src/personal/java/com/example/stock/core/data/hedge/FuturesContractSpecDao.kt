package com.example.stock.core.data.hedge

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
abstract class FuturesContractSpecDao {

    @Query("SELECT * FROM futures_contract_spec ORDER BY code")
    abstract fun observeAll(): Flow<List<FuturesContractSpecEntity>>

    @Query("SELECT COUNT(*) FROM futures_contract_spec")
    abstract suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    abstract suspend fun insertAllIgnore(specs: List<FuturesContractSpecEntity>)

    @Upsert
    abstract suspend fun upsert(spec: FuturesContractSpecEntity)

    @Query("DELETE FROM futures_contract_spec WHERE code = :code")
    abstract suspend fun delete(code: String)

    /** 替預設的四個契約補上期交所代碼（卡 3-6）；和 HedgeMigration5To6 用同一句 SQL */
    @Query(HedgeMigration5To6.FILL_DEFAULT_QUOTE_CODES_SQL)
    abstract suspend fun fillDefaultQuoteCodes()

    /**
     * 表是空的才寫入預設值，並補上期交所代碼；「檢查＋寫入」放在同一個 transaction，避免同時呼叫時重複判斷。
     * 只在全新安裝（或契約全刪光後重開 App）時執行，不會蓋掉使用者自己清掉的期交所代碼。
     */
    @Transaction
    open suspend fun insertDefaultsIfEmpty(defaults: List<FuturesContractSpecEntity>) {
        if (count() == 0) {
            insertAllIgnore(defaults)
            fillDefaultQuoteCodes()
        }
    }
}
