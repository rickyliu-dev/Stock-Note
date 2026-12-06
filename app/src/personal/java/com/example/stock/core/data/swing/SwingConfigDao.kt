package com.example.stock.core.data.swing

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface SwingConfigDao {

    /** 固定只有一列（id = 1）；還沒修改過時沒有資料列，回傳 null */
    @Query("SELECT * FROM swing_config WHERE id = 1")
    fun observe(): Flow<SwingConfigEntity?>

    @Upsert
    suspend fun upsert(config: SwingConfigEntity)

    /** 核心刪除帳戶後由 SwingAccountDeletionHook 呼叫：刪的是波段帳戶就清掉選擇，結算紀錄保留 */
    @Query("UPDATE swing_config SET swingAccountId = NULL WHERE swingAccountId = :accountId")
    suspend fun clearAccount(accountId: Long)
}
