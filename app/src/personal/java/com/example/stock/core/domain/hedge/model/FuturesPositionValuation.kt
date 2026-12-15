package com.example.stock.core.domain.hedge.model

/**
 * 一筆期貨部位加上估值，給期貨部位頁與週檢視頁顯示。
 *
 * @param spec 對應的契約設定；找不到（設定被刪）時為 null，此時其他欄位都無法計算
 * @param price 未平倉部位採用的現價與來源；已平倉或無法計算時為 null
 * @param notional 未平倉部位的名目（元）；已平倉或無法計算時為 null
 * @param profit 未平倉 = 未實現損益（不含手續費稅，含除息調整）；已平倉 = 已實現損益（扣掉進出場手續費稅與除息調整）；無法計算時為 null
 */
data class FuturesPositionValuation(
    val position: FuturesPosition,
    val spec: FuturesContractSpec?,
    val price: ResolvedFuturesPrice?,
    val notional: Long?,
    val profit: Long?
) {
    /** 契約設定找不到，名目與損益都算不出來 */
    val isUncomputable: Boolean get() = spec == null
}
