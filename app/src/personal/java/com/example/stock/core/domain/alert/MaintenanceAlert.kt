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
     * 質押維持率變差：一筆，或整合算的一家公司（2026-12-23）。
     * @param debtId 那一筆；整合時是有填股票的第一筆
     * @param symbol 質押股票代號；整合時多檔用「、」隔開
     * @param combinedCount 整合算了幾筆借款；單筆是 1
     * @param missingStockCount 整合裡沒填股票、股票當 0 算的有幾筆
     * @param ratioPct 質押維持率（%）= 質押股數 × 現價 ÷ 借款 × 100
     * @param linePct 跌破的那條線（注意線或補錢線，%）
     */
    data class Pledge(
        val debtId: Long,
        val name: String,
        val symbol: String,
        val level: PledgeAlertLevel,
        val ratioPct: Double,
        val linePct: Int,
        val combinedCount: Int = 1,
        val missingStockCount: Int = 0
    ) : MaintenanceAlert()
}
