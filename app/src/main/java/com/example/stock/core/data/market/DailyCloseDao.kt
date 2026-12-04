package com.example.stock.core.data.market

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert

@Dao
interface DailyCloseDao {

    /** 某日已經查過的代號（包含查過但沒有收盤的）。只存持有過的代號，一天最多幾十列 */
    @Query("SELECT * FROM daily_close WHERE date = :date")
    suspend fun findAllOn(date: String): List<DailyCloseEntity>

    @Upsert
    suspend fun upsertAll(items: List<DailyCloseEntity>)
}
