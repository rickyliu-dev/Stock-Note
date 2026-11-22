package com.example.stock.core.domain.hedge.repository

import com.example.stock.core.domain.hedge.model.HedgeCashBalance
import kotlinx.coroutines.flow.Flow

/** 活存與空單取利未買餘額的存取介面（輔助 A） */
interface HedgeCashBalanceRepository {

    /** 最新輸入的金額；還沒輸入過時為 null */
    fun observe(): Flow<HedgeCashBalance?>

    /** 覆蓋成新的金額 */
    suspend fun save(balance: HedgeCashBalance)
}
