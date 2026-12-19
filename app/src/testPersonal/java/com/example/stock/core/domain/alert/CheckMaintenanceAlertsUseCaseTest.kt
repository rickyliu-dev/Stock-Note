package com.example.stock.core.domain.alert

import com.example.stock.core.domain.hedge.model.HedgeOverview
import com.example.stock.core.domain.hedge.model.HedgeRules
import com.example.stock.core.domain.hedge.model.Maintenance
import com.example.stock.core.domain.hedge.model.MaintenanceEstimate
import com.example.stock.core.domain.hedge.model.MaintenanceStatus
import com.example.stock.core.domain.hedge.usecase.ObserveHedgeOverviewUseCase
import io.mockk.every
import io.mockk.mockk
import java.math.BigDecimal
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CheckMaintenanceAlertsUseCaseTest {

    private class FakePreferences(settings: MaintenanceAlertSettings) : MaintenanceAlertPreferences {
        private val state = MutableStateFlow(settings)
        var zone: HedgeAlertZone? = null
        override val settingsFlow: Flow<MaintenanceAlertSettings> = state
        override suspend fun setHedgeEnabled(enabled: Boolean) {
            state.value = state.value.copy(hedgeEnabled = enabled)
            zone = null
        }
        override suspend fun lastHedgeZone(): HedgeAlertZone? = zone
        override suspend fun setLastHedgeZone(zone: HedgeAlertZone?) {
            this.zone = zone
        }
    }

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

    private fun useCase(prefs: MaintenanceAlertPreferences, notifier: FakeNotifier, ratio: String?) =
        CheckMaintenanceAlertsUseCase(
            preferences = prefs,
            observeHedgeOverview = mockk<ObserveHedgeOverviewUseCase>().also {
                every { it.invoke() } returns flowOf(overview(ratio))
            },
            notifier = notifier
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
}
