package com.example.stock.core.domain.hedge.model

/**
 * 選擇 3 試算時，某一筆空單要平掉的部分（輔助 B）。
 *
 * @param lots 從這筆部位平掉的口數
 * @param price 平倉價採用的現價與來源（來源是進場價時，鎖定獲利為 0）
 * @param notional 平掉的名目（元）
 * @param profit 鎖定的獲利（元，未扣手續費稅）
 */
data class ClosedPortion(
    val position: FuturesPosition,
    val lots: Long,
    val price: ResolvedFuturesPrice,
    val notional: Long,
    val profit: Long
)
