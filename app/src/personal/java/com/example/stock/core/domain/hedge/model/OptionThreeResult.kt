package com.example.stock.core.domain.hedge.model

/**
 * 選擇 3（平倉鎖利）的試算結果（輔助 B）。金額單位都是元。
 *
 * @param portions 依「近月先、同月份進場最早的先」平掉的各筆部位
 * @param lockedProfit 鎖定的獲利合計（未扣手續費稅）
 * @param hasPositionWithoutPrice 有平到用進場價代替現價的部位（那幾筆鎖定獲利為 0）
 */
data class OptionThreeResult(
    val closeLots: Long,
    val portions: List<ClosedPortion>,
    val netShortBefore: Long,
    val netShortAfter: Long,
    val ratioBefore: HedgeRatio,
    val ratioAfter: HedgeRatio,
    val lockedProfit: Long,
    val hasPositionWithoutPrice: Boolean
)
