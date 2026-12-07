package com.example.stock.core.domain.hedge.model

import java.math.BigDecimal

/**
 * 可以參與組合建議的一個契約（雜項 23）。
 *
 * @param notionalPerLot 每口名目（元）= 現價 × 契約乘數
 * @param heldShortLots 目前這個契約的未平倉空單口數（減空不能超過它）
 * @param marginPerLot 每口原始保證金；0 代表還沒設定
 * @param priceSource 每口名目用的價格來源
 * @param priceMonth 價格的契約月份；proxy 概估時為 null
 */
data class ComboContract(
    val contractCode: String,
    val notionalPerLot: BigDecimal,
    val heldShortLots: Long,
    val marginPerLot: Long,
    val priceSource: ComboPriceSource,
    val priceMonth: String?
)
