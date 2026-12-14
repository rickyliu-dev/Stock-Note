package com.example.stock.core.data.hedge

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface OptionRentConfigDao {

    /** 固定只有一列（id = 1）；還沒修改過時沒有資料列，回傳 null */
    @Query("SELECT * FROM option_rent_config WHERE id = 1")
    fun observe(): Flow<OptionRentConfigEntity?>

    @Upsert
    suspend fun upsert(config: OptionRentConfigEntity)

    @Query("DELETE FROM option_rent_config")
    suspend fun clear()
}
