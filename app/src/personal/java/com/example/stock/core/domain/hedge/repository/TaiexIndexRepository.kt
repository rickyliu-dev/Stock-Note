package com.example.stock.core.domain.hedge.repository

import com.example.stock.core.domain.hedge.model.TaiexIndexReading
import java.math.BigDecimal
import kotlinx.coroutines.flow.Flow

/**
 * 加權指數（避險頁改版，2026-12-15）：從證交所公開的即時行情抓，抓不到時可以手動輸入。
 * 只存最新一筆，存在 DataStore，不動資料庫。
 */
interface TaiexIndexRepository {
    val reading: Flow<TaiexIndexReading?>

    /**
     * 抓最新指數並存起來。失敗時不丟例外，舊的讀數照留。
     * @param minAgeSeconds 上一次自動抓到距今不到這麼多秒就不再抓（打開畫面時用，避免重複請求）；0 = 一定抓
     * @return 失敗時的說明；成功或略過是 null
     */
    suspend fun refresh(minAgeSeconds: Long = 0L): String?

    suspend fun setManual(value: BigDecimal)
}
