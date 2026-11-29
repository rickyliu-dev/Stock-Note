package com.example.stock.core.domain.hedge.repository

import com.example.stock.core.domain.hedge.model.TaifexMarginTable

/**
 * 向期交所抓保證金一覽表（卡 30）。實作在 data 層（OkHttp），測試時換成固定的回應文字。
 */
interface FuturesMarginFetcher {

    /**
     * @return 原始回應文字（JSON 或 CSV，交給 TaifexMarginParser）
     * @throws Exception 網路錯誤或伺服器回應不是 200
     */
    suspend fun fetch(table: TaifexMarginTable): String
}
