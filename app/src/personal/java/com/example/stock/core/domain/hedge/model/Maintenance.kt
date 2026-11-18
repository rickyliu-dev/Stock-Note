package com.example.stock.core.domain.hedge.model

import java.math.BigDecimal

/**
 * 維持率的計算結果。
 *
 * @param ratioPct 維持率（%），例如 316.67；原始保證金合計為 0 時是 null。只用來顯示。
 * @param withdrawable 可出金金額（元）= max(0, 權益數 − 原始保證金合計 × 基準%)
 */
data class Maintenance(
    val ratioPct: BigDecimal?,
    val withdrawable: Long,
    val status: MaintenanceStatus
)
