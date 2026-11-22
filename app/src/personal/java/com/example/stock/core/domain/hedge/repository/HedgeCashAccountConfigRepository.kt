package com.example.stock.core.domain.hedge.repository

import com.example.stock.core.domain.hedge.model.HedgeCashAccountConfig
import kotlinx.coroutines.flow.Flow

/** 參與避險的現金帳戶設定（卡 29） */
interface HedgeCashAccountConfigRepository {

    /** 有設定過的帳戶；沒出現的帳戶視為不勾 */
    fun observeAll(): Flow<List<HedgeCashAccountConfig>>

    suspend fun save(config: HedgeCashAccountConfig)
}
