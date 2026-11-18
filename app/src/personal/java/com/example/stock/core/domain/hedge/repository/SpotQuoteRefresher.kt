package com.example.stock.core.domain.hedge.repository

import kotlinx.coroutines.flow.Flow
import kotlinx.datetime.Instant

/**
 * 更新現貨報價的介面（雜項 9）。實作在 core/data/hedge，包住核心既有的抓價與報價快取。
 *
 * 核心首頁只會更新「目前帳戶」持股的報價，避險要跨帳戶加總，所以另外提供這個入口。
 * 更新到的報價寫回核心的報價快取，SpotHoldingsSource 的 Flow 會跟著重新輸出。
 */
interface SpotQuoteRefresher {

    /**
     * 逐一抓報價並寫回快取。
     * @return 抓不到報價的代號；這些代號的快取不會被改動（不會被覆蓋成 0）
     */
    suspend fun refresh(symbols: Collection<String>): Set<String>

    /** 這次開啟 App 之後，避險頁最後一次更新報價的時間；還沒更新過時為 null */
    val lastRefreshedAt: Flow<Instant?>
}
