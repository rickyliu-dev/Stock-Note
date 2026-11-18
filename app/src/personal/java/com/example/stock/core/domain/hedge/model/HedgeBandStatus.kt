package com.example.stock.core.domain.hedge.model

/** 避險比例相對於區間的位置（避險功能架構 6.3） */
enum class HedgeBandStatus {
    /** 避險基礎 = 0：沒有勾選任何避險標的 */
    NO_BASE,

    /** 淨空單名目 = 0：無空單（比例 0%） */
    NO_SHORT,

    /** 比例低於區間下限 */
    BELOW,

    /** 區間內（含上下限） */
    IN_BAND,

    /** 比例高於區間上限 */
    ABOVE
}
