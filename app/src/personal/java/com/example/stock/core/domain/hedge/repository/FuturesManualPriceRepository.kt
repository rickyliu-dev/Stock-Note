package com.example.stock.core.domain.hedge.repository

import com.example.stock.core.domain.hedge.model.FuturesManualPrice
import kotlinx.coroutines.flow.Flow

/** 期貨手動現價的存取介面，以「契約＋月份」為鍵 */
interface FuturesManualPriceRepository {

    fun observeAll(): Flow<List<FuturesManualPrice>>

    /** 新增或覆蓋 */
    suspend fun upsert(price: FuturesManualPrice)

    /** 清除手動現價；不存在時不做任何事 */
    suspend fun delete(contractCode: String, contractMonth: String)
}
