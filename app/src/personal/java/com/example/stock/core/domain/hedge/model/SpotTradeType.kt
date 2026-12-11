package com.example.stock.core.domain.hedge.model

/** 卡 55：算「期間買賣」用的現貨交易類型。現金股息、股票股利、分割不算（已確認 4） */
enum class SpotTradeType {
    /** 買進：實際付出（成交金額 ＋ 手續費） */
    BUY,

    /** 賣出：實際收到（成交金額 − 手續費 − 稅） */
    SELL,

    /** 減資：退回的現金（退款 − 手續費），算賣出 */
    CAPITAL_REDUCTION
}
