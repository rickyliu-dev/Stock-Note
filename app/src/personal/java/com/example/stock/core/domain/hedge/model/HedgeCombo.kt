package com.example.stock.core.domain.hedge.model

import java.math.BigDecimal

/**
 * 一個候選組合（雜項 23）：調整後比例落在區間內。
 *
 * @param legs 要調整的契約，依每口名目由大到小
 * @param totalLots 總口數 = 各契約調整口數的絕對值相加
 * @param notionalAfter 調整後的淨空單名目（元，未四捨五入）
 * @param ratioAfter 調整後的比例（0.2933 代表 29.33%）
 * @param marginRequired 加空需要的原始保證金合計（只算加空的口數，減空不算）；有加空的契約還沒設定每口原始保證金時為 null
 */
data class HedgeCombo(
    val legs: List<ComboLeg>,
    val totalLots: Long,
    val notionalAfter: BigDecimal,
    val ratioAfter: BigDecimal,
    val marginRequired: Long?
)
