package com.example.stock.core.domain.alert

import com.example.stock.core.domain.debt.DebtRecord
import com.example.stock.core.domain.debt.DebtRepository
import com.example.stock.core.domain.debt.DebtType
import com.example.stock.core.domain.debt.PledgeAlertLevel
import com.example.stock.core.domain.debt.PledgeAlertPreferences
import com.example.stock.core.domain.debt.PledgeAlertThresholds
import com.example.stock.core.domain.debt.PledgeCompany
import com.example.stock.core.domain.debt.PledgeCompanyRepository
import com.example.stock.core.domain.debt.PledgeRatioMode
import com.example.stock.core.domain.hedge.model.HedgeOverview
import com.example.stock.core.domain.hedge.model.HedgeRules
import com.example.stock.core.domain.hedge.model.Maintenance
import com.example.stock.core.domain.hedge.model.MaintenanceEstimate
import com.example.stock.core.domain.hedge.model.MaintenanceStatus
import com.example.stock.core.domain.hedge.repository.HedgeClock
import com.example.stock.core.domain.hedge.repository.SpotHoldingsSource
import com.example.stock.core.domain.hedge.usecase.ObserveHedgeOverviewUseCase
import io.mockk.every
import io.mockk.mockk
import java.math.BigDecimal
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CheckMaintenanceAlertsUseCaseTest {

    private class FakePreferences(settings: MaintenanceAlertSettings) : MaintenanceAlertPreferences {
        private val state = MutableStateFlow(settings)
        var zone: HedgeAlertZone? = null
        var pledgeLevels: Map<Long, PledgeAlertLevel> = emptyMap()
        override val settingsFlow: Flow<MaintenanceAlertSettings> = state
        override suspend fun setHedgeEnabled(enabled: Boolean) {
            state.value = state.value.copy(hedgeEnabled = enabled)
            zone = null
        }
        override suspend fun lastHedgeZone(): HedgeAlertZone? = zone
        override suspend fun setLastHedgeZone(zone: HedgeAlertZone?) {
            this.zone = zone
        }
        override suspend fun setPledgeEnabled(enabled: Boolean) {
            state.value = state.value.copy(pledgeEnabled = enabled)
            pledgeLevels = emptyMap()
        }
        override suspend fun lastPledgeLevels(): Map<Long, PledgeAlertLevel> = pledgeLevels
        override suspend fun setLastPledgeLevels(levels: Map<Long, PledgeAlertLevel>) {
            pledgeLevels = levels
        }
        override suspend fun clearPledgeLevels(debtIds: Set<Long>) {
            pledgeLevels = pledgeLevels - debtIds
        }
    }

    private val today = LocalDate(2026, 12, 19)

    private fun pledge(id: Long, shares: Long, principal: Long, symbol: String? = "0050", companyId: Long = id) = DebtRecord(
        id = id,
        type = DebtType.PLEDGE,
        name = "質押$companyId",
        principal = principal,
        annualRatePpm = 39_800L,
        startDate = LocalDate(2026, 1, 1),
        pledgedSymbol = symbol,
        pledgedShares = shares.takeIf { symbol != null },
        pledgeCompanyId = companyId
    )

    private class FakeNotifier : MaintenanceAlertNotifier {
        val sent = mutableListOf<MaintenanceAlert>()
        override fun notify(alerts: List<MaintenanceAlert>) {
            sent += alerts
        }
        override fun notifyTest(): Boolean = true
    }

    private fun overview(ratio: String?): HedgeOverview {
        val overview = mockk<HedgeOverview>()
        every { overview.rules } returns HedgeRules(maintenanceFloorPct = 200L, withdrawTriggerPct = 400L)
        every { overview.maintenanceEstimate } returns ratio?.let {
            MaintenanceEstimate(
                equity = 0L,
                originalMarginTotal = 0L,
                pnlChange = 0L,
                netTransferChange = 0L,
                maintenance = Maintenance(BigDecimal(it), 0L, MaintenanceStatus.OK)
            )
        }
        return overview
    }

    private fun useCase(
        prefs: MaintenanceAlertPreferences,
        notifier: FakeNotifier,
        ratio: String?,
        debts: List<DebtRecord> = emptyList(),
        quotes: Map<String, BigDecimal> = emptyMap(),
        separateCompanies: Set<Long> = emptySet()
    ) = CheckMaintenanceAlertsUseCase(
        preferences = prefs,
        observeHedgeOverview = mockk<ObserveHedgeOverviewUseCase>().also {
            every { it.invoke() } returns flowOf(overview(ratio))
        },
        notifier = notifier,
        debtRepository = mockk<DebtRepository>().also { every { it.observeAll() } returns flowOf(debts) },
        spotHoldingsSource = mockk<SpotHoldingsSource>().also { every { it.observeQuotePrices() } returns flowOf(quotes) },
        pledgeAlertPreferences = object : PledgeAlertPreferences {
            override val thresholdsFlow = flowOf(PledgeAlertThresholds.DEFAULT)
            override suspend fun setThresholds(thresholds: PledgeAlertThresholds) = Unit
        },
        pledgeCompanyRepository = mockk<PledgeCompanyRepository>().also {
            val companies = debts.mapNotNull { debt -> debt.pledgeCompanyId }.distinct().map { id ->
                PledgeCompany(id, "質押$id", if (id in separateCompanies) PledgeRatioMode.SEPARATE else PledgeRatioMode.COMBINED)
            }
            every { it.observeAll() } returns flowOf(companies)
        },
        clock = object : HedgeClock {
            override fun today(): LocalDate = today
            override fun now(): Instant = Instant.parse("2026-12-19T02:00:00Z")
        }
    )

    @Test
    fun disabled_doesNothing() = runTest {
        val prefs = FakePreferences(MaintenanceAlertSettings(hedgeEnabled = false))
        val notifier = FakeNotifier()
        assertTrue(useCase(prefs, notifier, "150").invoke().isEmpty())
        assertTrue(notifier.sent.isEmpty())
        assertEquals(null, prefs.zone)
    }

    @Test
    fun belowFloor_notifiesOnce_thenStaysQuiet() = runTest {
        val prefs = FakePreferences(MaintenanceAlertSettings(hedgeEnabled = true))
        val notifier = FakeNotifier()
        useCase(prefs, notifier, "180").invoke()
        useCase(prefs, notifier, "185").invoke()
        assertEquals(1, notifier.sent.size)
        val alert = notifier.sent.single() as MaintenanceAlert.Hedge
        assertEquals(HedgeAlertZone.LOW, alert.zone)
        assertEquals(200L, alert.lowPct)
        assertEquals(HedgeAlertZone.LOW, prefs.zone)
    }

    @Test
    fun aboveTrigger_notifiesHigh() = runTest {
        val prefs = FakePreferences(MaintenanceAlertSettings(hedgeEnabled = true))
        prefs.zone = HedgeAlertZone.NORMAL
        val notifier = FakeNotifier()
        useCase(prefs, notifier, "420").invoke()
        assertEquals(HedgeAlertZone.HIGH, (notifier.sent.single() as MaintenanceAlert.Hedge).zone)
    }

    @Test
    fun noEstimate_keepsPreviousZone() = runTest {
        val prefs = FakePreferences(MaintenanceAlertSettings(hedgeEnabled = true))
        prefs.zone = HedgeAlertZone.LOW
        val notifier = FakeNotifier()
        useCase(prefs, notifier, null).invoke()
        assertTrue(notifier.sent.isEmpty())
        assertEquals(HedgeAlertZone.LOW, prefs.zone)
    }

    @Test
    fun pledge_notifiesWhenGettingWorse_only() = runTest {
        val prefs = FakePreferences(MaintenanceAlertSettings(pledgeEnabled = true))
        val notifier = FakeNotifier()
        // 1000 股 × 現價 ÷ 借款 100,000：價 250 → 250%、190 → 190%、150 → 150%、165 → 165%
        val debts = listOf(pledge(id = 7, shares = 1000, principal = 100_000))
        for (price in listOf("250", "190", "185", "150", "165")) {
            useCase(prefs, notifier, null, debts, mapOf("0050" to BigDecimal(price))).invoke()
        }
        val levels = notifier.sent.map { (it as MaintenanceAlert.Pledge).level }
        assertEquals(listOf(PledgeAlertLevel.WATCH, PledgeAlertLevel.TOP_UP), levels)
        assertEquals(160, (notifier.sent.last() as MaintenanceAlert.Pledge).linePct)
        // 165% 還沒回到 170%，仍算「要先補錢」
        assertEquals(mapOf(7L to PledgeAlertLevel.TOP_UP), prefs.pledgeLevels)
    }

    @Test
    fun pledge_withoutQuote_keepsState_andDeletedPledgeDropped() = runTest {
        val prefs = FakePreferences(MaintenanceAlertSettings(pledgeEnabled = true))
        prefs.pledgeLevels = mapOf(7L to PledgeAlertLevel.WATCH, 9L to PledgeAlertLevel.OK)
        val notifier = FakeNotifier()
        useCase(prefs, notifier, null, listOf(pledge(id = 7, shares = 1000, principal = 100_000))).invoke()
        assertTrue(notifier.sent.isEmpty())
        assertEquals(mapOf(7L to PledgeAlertLevel.WATCH), prefs.pledgeLevels)
    }

    // ---- 同一家公司（2026-12-23） ----

    /** A 單獨 300%、B 單獨 140%（低於補錢線），兩筆整合 220%（正常） */
    private val sameCompany = listOf(
        pledge(id = 1, shares = 3000, principal = 100_000, companyId = 5),
        pledge(id = 2, shares = 1400, principal = 100_000, symbol = "0056", companyId = 5)
    )
    private val at100 = mapOf("0050" to BigDecimal("100"), "0056" to BigDecimal("100"))

    @Test
    fun combined_looksAtWholeCompany_separate_looksAtEach() = runTest {
        val on = MaintenanceAlertSettings(pledgeEnabled = true)
        assertTrue(useCase(FakePreferences(on), FakeNotifier(), null, sameCompany, at100).invoke().isEmpty())

        val alert = useCase(FakePreferences(on), FakeNotifier(), null, sameCompany, at100, setOf(5L)).invoke()
            .single() as MaintenanceAlert.Pledge
        assertEquals(2L, alert.debtId)
        assertEquals(PledgeAlertLevel.TOP_UP, alert.level)
        assertEquals(140.0, alert.ratioPct, 1e-9)
        assertEquals(1, alert.combinedCount)
    }

    @Test
    fun combined_notifiesOncePerCompany_andStoresLevelForEachRecord() = runTest {
        val prefs = FakePreferences(MaintenanceAlertSettings(pledgeEnabled = true))
        val notifier = FakeNotifier()
        // 價 80 → 整合 176%
        val quotes = at100.mapValues { BigDecimal("80") }
        repeat(2) { useCase(prefs, notifier, null, sameCompany, quotes).invoke() }
        val alert = notifier.sent.single() as MaintenanceAlert.Pledge
        assertEquals("質押5", alert.name)
        assertEquals("0050、0056", alert.symbol)
        assertEquals(PledgeAlertLevel.WATCH, alert.level)
        assertEquals(176.0, alert.ratioPct, 1e-9)
        assertEquals(2, alert.combinedCount)
        assertEquals(mapOf(1L to PledgeAlertLevel.WATCH, 2L to PledgeAlertLevel.WATCH), prefs.pledgeLevels)
    }

    @Test
    fun combined_missingQuote_fallsBackToEachRecord() = runTest {
        val prefs = FakePreferences(MaintenanceAlertSettings(pledgeEnabled = true))
        val quotes = mapOf("0056" to BigDecimal("100"))
        val alert = useCase(prefs, FakeNotifier(), null, sameCompany, quotes).invoke().single() as MaintenanceAlert.Pledge
        assertEquals(2L, alert.debtId)
        assertEquals(PledgeAlertLevel.TOP_UP, alert.level)
    }

    @Test
    fun combined_loanWithoutStock_lowersRatio() = runTest {
        val prefs = FakePreferences(MaintenanceAlertSettings(pledgeEnabled = true))
        // 300,000 ÷ (100,000 + 100,000) = 150%
        val debts = listOf(sameCompany[0], pledge(id = 3, shares = 0, principal = 100_000, symbol = null, companyId = 5))
        val alert = useCase(prefs, FakeNotifier(), null, debts, at100).invoke().single() as MaintenanceAlert.Pledge
        assertEquals(150.0, alert.ratioPct, 1e-9)
        assertEquals(PledgeAlertLevel.TOP_UP, alert.level)
        assertEquals(1, alert.missingStockCount)
        assertEquals(mapOf(1L to PledgeAlertLevel.TOP_UP), prefs.pledgeLevels)
    }

    @Test
    fun combined_differentPreviousLevels_usesBetterOne_soItNotifies() = runTest {
        val prefs = FakePreferences(MaintenanceAlertSettings(pledgeEnabled = true))
        prefs.pledgeLevels = mapOf(1L to PledgeAlertLevel.OK, 2L to PledgeAlertLevel.TOP_UP)
        val quotes = at100.mapValues { BigDecimal("80") }
        assertEquals(1, useCase(prefs, FakeNotifier(), null, sameCompany, quotes).invoke().size)
    }

    @Test
    fun combined_notStarted_keepsState_andIsLeftOut() = runTest {
        val prefs = FakePreferences(MaintenanceAlertSettings(pledgeEnabled = true))
        prefs.pledgeLevels = mapOf(2L to PledgeAlertLevel.WATCH)
        val debts = listOf(sameCompany[0], sameCompany[1].copy(startDate = LocalDate(2026, 12, 20)))
        assertTrue(useCase(prefs, FakeNotifier(), null, debts, at100).invoke().isEmpty())
        assertEquals(mapOf(1L to PledgeAlertLevel.OK, 2L to PledgeAlertLevel.WATCH), prefs.pledgeLevels)
    }

    @Test
    fun collateralOnly_raisesCompanyRatio_andNeverAlertsAlone() = runTest {
        val on = MaintenanceAlertSettings(pledgeEnabled = true)
        // 單獨 140%；補 0056 1000 股後整合 240%
        val debts = listOf(sameCompany[1], pledge(id = 8, shares = 1000, principal = 0, companyId = 5))
        assertTrue(useCase(FakePreferences(on), FakeNotifier(), null, debts, at100).invoke().isEmpty())

        val separate = useCase(FakePreferences(on), FakeNotifier(), null, debts, at100, setOf(5L)).invoke()
        assertEquals(2L, (separate.single() as MaintenanceAlert.Pledge).debtId)
    }

    @Test
    fun loanPaidOff_dropsOldLevel_soBorrowingAgainNotifies() = runTest {
        val prefs = FakePreferences(MaintenanceAlertSettings(pledgeEnabled = true))
        val borrowed = pledge(id = 1, shares = 1400, principal = 100_000)
        assertEquals(1, useCase(prefs, FakeNotifier(), null, listOf(borrowed), at100).invoke().size)
        assertTrue(useCase(prefs, FakeNotifier(), null, listOf(borrowed.copy(principal = 0)), at100).invoke().isEmpty())
        assertTrue(prefs.pledgeLevels.isEmpty())
        assertEquals(1, useCase(prefs, FakeNotifier(), null, listOf(borrowed), at100).invoke().size)
    }
}
