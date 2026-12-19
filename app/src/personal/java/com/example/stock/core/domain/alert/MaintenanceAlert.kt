package com.example.stock.core.domain.alert

import com.example.stock.core.domain.debt.PledgeAlertLevel

/** 這一次檢查要推的通知（2026-12-19） */
sealed class MaintenanceAlert {

    /**
     * 期貨估算維持率跨線。
     * @param ratioPct 估算維持率（%）
     * @param lowPct 維持率下限（%）
     * @param highPct 出金門檻（%）
     */
    data class Hedge(
        val zone: HedgeAlertZone,
        val ratioPct: Double,
        val lowPct: Long,
        val highPct: Long
    ) : MaintenanceAlert()

    /**
     * 一筆質押的維持率變差。
     * @param ratioPct 質押維持率（%）= 質押股數 × 現價 ÷ 借款 × 100
     * @param linePct 跌破的那條線（注意線或補錢線，%）
     */
    data class Pledge(
        val debtId: Long,
        val name: String,
        val symbol: String,
        val level: PledgeAlertLevel,
        val ratioPct: Double,
        val linePct: Int
    ) : MaintenanceAlert()
}
