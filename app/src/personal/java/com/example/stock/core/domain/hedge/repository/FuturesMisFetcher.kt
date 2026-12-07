package com.example.stock.core.domain.hedge.repository

import com.example.stock.core.domain.hedge.model.TaifexMisProduct
import com.example.stock.core.domain.hedge.model.TaifexMisSession

/** 抓期交所 MIS 的盤中／夜盤報價（雜項 24 第二段）；回傳原始 JSON 文字，由 TaifexMisParser 解析 */
interface FuturesMisFetcher {
    /** @throws Exception 連線失敗或 HTTP 不是 2xx */
    suspend fun fetchQuoteList(product: TaifexMisProduct, session: TaifexMisSession): String
}
