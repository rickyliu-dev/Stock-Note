package com.example.stock.core.domain.hedge.repository

import com.example.stock.core.domain.hedge.model.HedgeRules
import kotlinx.coroutines.flow.Flow

/** 避險規則參數的存取介面 */
interface HedgeRulesRepository {

    /** 目前的規則；還沒修改過時是 HedgeRules 的預設值 */
    fun observe(): Flow<HedgeRules>

    suspend fun save(rules: HedgeRules)

    /** 恢復預設 */
    suspend fun reset()
}
