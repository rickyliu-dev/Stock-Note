package com.example.stock.core.domain.alert

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MaintenanceAlertRulesTest {

    private fun zone(ratio: Double, previous: HedgeAlertZone?) =
        MaintenanceAlertRules.hedgeZone(ratio, lowPct = 200.0, highPct = 400.0, previous = previous)

    @Test
    fun hedgeZone_boundaries_withoutPrevious() {
        assertEquals(HedgeAlertZone.LOW, zone(199.9, null))
        assertEquals(HedgeAlertZone.NORMAL, zone(200.0, null))
        assertEquals(HedgeAlertZone.NORMAL, zone(399.9, null))
        assertEquals(HedgeAlertZone.HIGH, zone(400.0, null))
    }

    @Test
    fun hedgeZone_staysLow_untilTenPointsAboveFloor() {
        assertEquals(HedgeAlertZone.LOW, zone(205.0, HedgeAlertZone.LOW))
        assertEquals(HedgeAlertZone.LOW, zone(209.9, HedgeAlertZone.LOW))
        assertEquals(HedgeAlertZone.NORMAL, zone(210.0, HedgeAlertZone.LOW))
    }

    @Test
    fun hedgeZone_staysHigh_untilTenPointsBelowTrigger() {
        assertEquals(HedgeAlertZone.HIGH, zone(395.0, HedgeAlertZone.HIGH))
        assertEquals(HedgeAlertZone.HIGH, zone(390.0, HedgeAlertZone.HIGH))
        assertEquals(HedgeAlertZone.NORMAL, zone(389.9, HedgeAlertZone.HIGH))
    }

    @Test
    fun hedgeZone_jumpsStraightAcross() {
        assertEquals(HedgeAlertZone.HIGH, zone(450.0, HedgeAlertZone.LOW))
        assertEquals(HedgeAlertZone.LOW, zone(150.0, HedgeAlertZone.HIGH))
    }

    @Test
    fun shouldNotifyHedge_onlyOnEnteringOutsideZone() {
        assertTrue(MaintenanceAlertRules.shouldNotifyHedge(null, HedgeAlertZone.LOW))
        assertTrue(MaintenanceAlertRules.shouldNotifyHedge(HedgeAlertZone.NORMAL, HedgeAlertZone.HIGH))
        assertTrue(MaintenanceAlertRules.shouldNotifyHedge(HedgeAlertZone.HIGH, HedgeAlertZone.LOW))
        assertFalse(MaintenanceAlertRules.shouldNotifyHedge(HedgeAlertZone.LOW, HedgeAlertZone.LOW))
        assertFalse(MaintenanceAlertRules.shouldNotifyHedge(HedgeAlertZone.LOW, HedgeAlertZone.NORMAL))
        assertFalse(MaintenanceAlertRules.shouldNotifyHedge(null, HedgeAlertZone.NORMAL))
    }

    @Test
    fun hedge_sequence_notifiesOncePerCrossing() {
        // 250 → 195（通知）→ 198 → 205（還在緩衝內）→ 197（不再通知）→ 215（回來）→ 190（再通知）
        var previous: HedgeAlertZone? = null
        var notified = 0
        for (ratio in listOf(250.0, 195.0, 198.0, 205.0, 197.0, 215.0, 190.0)) {
            val current = zone(ratio, previous)
            if (MaintenanceAlertRules.shouldNotifyHedge(previous, current)) notified++
            previous = current
        }
        assertEquals(2, notified)
    }
}
