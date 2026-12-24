package com.example.stock.core.domain.alert

import com.example.stock.core.domain.debt.DebtCalculator
import com.example.stock.core.domain.debt.DebtRecord
import com.example.stock.core.domain.debt.DebtRepository
import com.example.stock.core.domain.debt.PledgeAlertLevel
import com.example.stock.core.domain.debt.PledgeAlertPreferences
import com.example.stock.core.domain.debt.PledgeCompanyRepository
import com.example.stock.core.domain.debt.PledgeGroup
import com.example.stock.core.domain.hedge.repository.HedgeClock
import com.example.stock.core.domain.hedge.repository.SpotHoldingsSource
import com.example.stock.core.domain.hedge.usecase.ObserveHedgeOverviewUseCase
import javax.inject.Inject
import kotlinx.coroutines.flow.first

/**
 * 檢查維持率要不要通知（2026-12-19）。不抓報價：用目前快取的報價算（抓報價由背景工作或畫面負責）。
 *
 * 期貨：用避險頁的「估算維持率」，低於維持率下限、或達到出金門檻時通知；兩條線就是規則參數（或出金門檻預設組）裡的數字。
 * 估算不出來時（沒有維持率紀錄、舊紀錄、有部位算不出損益）不通知，也不改上一次的狀態。
 *
 * 質押：用快取的現價算維持率，照資產頁的兩條提醒線（注意、要先補錢），變差時通知。
 * 同一家公司照選的算法（2026-12-23）：整合 = 整家一個維持率、一則通知；單筆 = 有填股票和股數的每筆各自看。
 * 選整合但缺報價算不出來時，先照單筆看。只補擔保品的（2026-12-24）算進整合，自己不會單獨通知。
 * 沒有報價、還沒開始的質押跳過（保留上一次的狀態）；刪掉的質押狀態一起清掉。
 *
 * @return 這次推出去的通知（測試和「現在檢查一次」用）
 */
class CheckMaintenanceAlertsUseCase @Inject constructor(
    private val preferences: MaintenanceAlertPreferences,
    private val observeHedgeOverview: ObserveHedgeOverviewUseCase,
    private val notifier: MaintenanceAlertNotifier,
    private val debtRepository: DebtRepository,
    private val spotHoldingsSource: SpotHoldingsSource,
    private val pledgeAlertPreferences: PledgeAlertPreferences,
    private val pledgeCompanyRepository: PledgeCompanyRepository,
    private val clock: HedgeClock
) {

    suspend operator fun invoke(): List<MaintenanceAlert> {
        val settings = preferences.settingsFlow.first()
        val alerts = mutableListOf<MaintenanceAlert>()
        if (settings.hedgeEnabled) checkHedge()?.let { alerts += it }
        if (settings.pledgeEnabled) alerts += checkPledges()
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

    private suspend fun checkPledges(): List<MaintenanceAlert.Pledge> {
        val today = clock.today()
        val quotes = spotHoldingsSource.observeQuotePrices().first()
        val groups = PledgeGroup.groupsOf(
            records = debtRepository.observeAll().first(),
            quotes = quotes,
            today = today,
            companies = pledgeCompanyRepository.observeAll().first()
        )
        val thresholds = pledgeAlertPreferences.thresholdsFlow.first()
        val previousLevels = preferences.lastPledgeLevels()
        val nextLevels = mutableMapOf<Long, PledgeAlertLevel>()
        val alerts = mutableListOf<MaintenanceAlert.Pledge>()
        fun lineOf(level: PledgeAlertLevel) =
            if (level == PledgeAlertLevel.TOP_UP) thresholds.topUpPercent else thresholds.watchPercent

        fun checkCombined(group: PledgeGroup, ratio: Double) {
            val combined = group.combined
            combined.notStarted.forEach { record -> previousLevels[record.id]?.let { nextLevels[record.id] = it } }
            val withStock = combined.withStock
            // 上一次的狀態不一樣時（例如剛有一筆改到這家）用比較好的那個：寧可多通知一次，不要漏掉
            val previous = withStock.mapNotNull { previousLevels[it.id] }.minByOrNull { it.ordinal }
            val level = MaintenanceAlertRules.pledgeLevel(ratio, thresholds, previous)
            withStock.forEach { nextLevels[it.id] = level }
            if (MaintenanceAlertRules.shouldNotifyPledge(previous, level)) {
                alerts += MaintenanceAlert.Pledge(
                    debtId = withStock.first().id,
                    name = group.company.name,
                    symbol = withStock.mapNotNull { it.pledgedSymbol }.distinct().joinToString("、"),
                    level = level,
                    ratioPct = ratio,
                    linePct = lineOf(level),
                    combinedCount = combined.counted.size,
                    missingStockCount = combined.missingStock.size
                )
            }
        }

        fun checkSingle(record: DebtRecord) {
            // 只補擔保品的沒有自己的維持率；狀態也不留，之後再借款時當成第一次檢查
            if (record.isCollateralOnly) return
            val previous = previousLevels[record.id]
            val symbol = record.pledgedSymbol
            val ratio = symbol?.let { quotes[it] }?.let { DebtCalculator.pledgeMaintenancePercent(record, it.toDouble()) }
            if (symbol == null || ratio == null || today < record.startDate) {
                previous?.let { nextLevels[record.id] = it }
                return
            }
            val level = MaintenanceAlertRules.pledgeLevel(ratio, thresholds, previous)
            nextLevels[record.id] = level
            if (MaintenanceAlertRules.shouldNotifyPledge(previous, level)) {
                alerts += MaintenanceAlert.Pledge(record.id, record.name, symbol, level, ratio, lineOf(level))
            }
        }

        for (group in groups) {
            val combinedRatio = group.combined.percent.takeIf { group.usesCombined }
            if (combinedRatio != null) checkCombined(group, combinedRatio) else group.records.forEach { checkSingle(it) }
        }
        if (nextLevels != previousLevels) preferences.setLastPledgeLevels(nextLevels)
        return alerts
    }
}
