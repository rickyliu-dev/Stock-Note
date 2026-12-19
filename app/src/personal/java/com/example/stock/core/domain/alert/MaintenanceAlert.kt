package com.example.stock.core.domain.alert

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
}
