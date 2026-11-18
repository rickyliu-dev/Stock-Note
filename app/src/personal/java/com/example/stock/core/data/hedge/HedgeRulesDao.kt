package com.example.stock.core.data.hedge

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface HedgeRulesDao {

    /** 固定只有一列（id = 1）；還沒修改過時沒有資料列，回傳 null */
    @Query("SELECT * FROM hedge_rules WHERE id = 1")
    fun observe(): Flow<HedgeRulesEntity?>

    @Upsert
    suspend fun upsert(rules: HedgeRulesEntity)

    /** 恢復預設：刪掉資料列，之後讀到的就是預設值 */
    @Query("DELETE FROM hedge_rules")
    suspend fun clear()
}
