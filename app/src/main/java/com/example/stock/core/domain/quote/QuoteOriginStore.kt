package com.example.stock.core.domain.quote

import kotlinx.coroutines.flow.Flow

/** 各代號目前價格的來源。只放記憶體，重開 App 後到第一次更新前是空的 */
interface QuoteOriginStore {
    val origins: Flow<Map<String, QuoteOrigin>>

    /** 只更新傳入的代號 */
    fun put(origins: Map<String, QuoteOrigin>)
}
