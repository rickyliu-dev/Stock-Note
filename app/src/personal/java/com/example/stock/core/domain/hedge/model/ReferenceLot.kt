package com.example.stock.core.domain.hedge.model

import java.math.BigDecimal

/**
 * 建議口數與加空資金試算用的「那一口」（避險功能架構 6.4）：哪個契約、每口名目多少。
 *
 * @param notionalPerLot 每口名目（元）= 現價 × 契約乘數
 */
data class ReferenceLot(
    val spec: FuturesContractSpec,
    val notionalPerLot: BigDecimal
)
