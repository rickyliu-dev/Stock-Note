package com.example.stock.core.domain.hedge.repository

import com.example.stock.core.domain.hedge.model.FuturesQuote
import kotlinx.coroutines.flow.Flow

/** 自動抓到的期貨價格（卡 3-6），以「契約＋月份」為鍵，只存最新一筆 */
interface FuturesQuoteRepository {

    fun observeAll(): Flow<List<FuturesQuote>>

    /** 新增或覆蓋；沒有傳進來的契約月份保留舊的價格 */
    suspend fun saveAll(quotes: List<FuturesQuote>)
}
