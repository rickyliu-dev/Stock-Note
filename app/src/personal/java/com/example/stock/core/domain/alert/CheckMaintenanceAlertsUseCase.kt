package com.example.stock.core.domain.alert

import com.example.stock.core.domain.hedge.usecase.ObserveHedgeOverviewUseCase
import javax.inject.Inject
import kotlinx.coroutines.flow.first

/**
 * 檢查維持率要不要通知（2026-12-19）。不抓報價：用目前快取的報價算（抓報價由背景工作或畫面負責）。
 *
 * 期貨：用避險頁的「估算維持率」，低於維持率下限、或達到出金門檻時通知；兩條線就是規則參數（或出金門檻預設組）裡的數字。
 * 估算不出來時（沒有維持率紀錄、舊紀錄、有部位算不出損益）不通知，也不改上一次的狀態。
 *
 * @return 這次推出去的通知（測試和「現在檢查一次」用）
 */
class CheckMaintenanceAlertsUseCase @Inject constructor(
    private val preferences: MaintenanceAlertPreferences,
    private val observeHedgeOverview: ObserveHedgeOverviewUseCase,
    private val notifier: MaintenanceAlertNotifier
) {

    suspend operator fun invoke(): List<MaintenanceAlert> {
        val settings = preferences.settingsFlow.first()
        val alerts = mutableListOf<MaintenanceAlert>()
        if (settings.hedgeEnabled) checkHedge()?.let { alerts += it }
        if (alerts.isNotEmpty()) notifier.notify(alerts)
        return alerts
    }

    private suspend fun checkHedge(): MaintenanceAlert.Hedge? {
        val overview = observeHedgeOverview().first()
        val ratio = overview.maintenanceEstimate?.maintenance?.ratioPct?.toDouble() ?: return null
        val rules = overview.rules
        val previous = preferences.lastHedgeZone()
        val zone = MaintenanceAlertRules.hedgeZone(
            ratioPct = ratio,
            lowPct = rules.maintenanceFloorPct.toDouble(),
            highPct = rules.withdrawTriggerPct.toDouble(),
            previous = previous
        )
        if (zone != previous) preferences.setLastHedgeZone(zone)
        if (!MaintenanceAlertRules.shouldNotifyHedge(previous, zone)) return null
        return MaintenanceAlert.Hedge(zone, ratio, rules.maintenanceFloorPct, rules.withdrawTriggerPct)
    }
}
