package com.example.stock.core.domain.hedge.repository

import com.example.stock.core.domain.hedge.model.FuturesContractSpec
import kotlinx.coroutines.flow.Flow

/** 期貨契約設定的存取介面（實作在 core/data/hedge，資料存在 HedgeDatabase） */
interface FuturesContractSpecRepository {

    /** 所有契約設定，依代碼排序。表是空的時候會先寫入預設的四個契約 */
    fun observeAll(): Flow<List<FuturesContractSpec>>

    /** 新增或覆蓋（以 code 為鍵） */
    suspend fun upsert(spec: FuturesContractSpec)

    /** 刪除；有沒有部位在用由 UseCase 先檢查 */
    suspend fun delete(code: String)
}
