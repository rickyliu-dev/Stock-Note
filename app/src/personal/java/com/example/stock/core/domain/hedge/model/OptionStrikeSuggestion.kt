package com.example.stock.core.domain.hedge.model

import java.math.BigDecimal

/**
 * 依加權指數建議的收租履約價（2026-12-15，Ricky 12/14 提的「建議 SC／SP 點位」）。
 *
 * @param type Bear Call 或 Bull Put
 * @param targetPrice 還沒取整的點位 = 指數 × (1 ± 履約價距離幅度)
 * @param sellStrike 建議賣方履約價：Call 往上取到履約價間距的整數倍（SC），Put 往下取（SP）
 * @param buyStrike 建議買方履約價 = 賣方 ± 寬度；沒給寬度時 null
 * @param strikeInterval 用的履約價間距（點）
 */
data class OptionStrikeSuggestion(
    val type: OptionSpreadType,
    val targetPrice: BigDecimal,
    val sellStrike: Long,
    val buyStrike: Long?,
    val strikeInterval: Long
)
