package com.example.stock.core.domain.hedge.repository

import com.example.stock.core.domain.hedge.model.FuturesPosition
import kotlinx.coroutines.flow.Flow

/** 期貨部位的存取介面（期貨部位是全域的，不分帳戶） */
interface FuturesPositionRepository {

    /** 所有部位（未平倉與已平倉） */
    fun observeAll(): Flow<List<FuturesPosition>>

    suspend fun getById(id: Long): FuturesPosition?

    /** 某個契約代碼有幾筆部位在用（含已平倉），刪除契約設定前檢查用 */
    suspend fun countByContract(contractCode: String): Int

    /** @return 新的一列的 id */
    suspend fun insert(position: FuturesPosition): Long

    suspend fun update(position: FuturesPosition)

    suspend fun delete(id: Long)

    /**
     * 部分平倉：[closedPart] 覆蓋原本那一列，[remainingPart] 新增成另一列，
     * 兩個動作在同一個資料庫 transaction 內完成。
     */
    suspend fun splitClose(closedPart: FuturesPosition, remainingPart: FuturesPosition)
}
