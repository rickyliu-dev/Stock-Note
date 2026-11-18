package com.example.stock.core.domain.hedge.model

/**
 * 平倉後的結果。
 *
 * @param closed 已平倉的那一列（沿用原本的 id）
 * @param remaining 部分平倉時剩下的口數（新的一列，id = 0）；全部平倉時為 null，不拆列
 */
data class FuturesCloseSplit(
    val closed: FuturesPosition,
    val remaining: FuturesPosition?
)
