package com.example.stock.core.domain.alert

import com.example.stock.core.domain.debt.PledgeAlertLevel
import com.example.stock.core.domain.debt.PledgeAlertThresholds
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

    private fun pledge(ratio: Double, previous: PledgeAlertLevel?) =
        MaintenanceAlertRules.pledgeLevel(ratio, PledgeAlertThresholds.DEFAULT, previous)

    @Test
    fun pledgeLevel_getsWorseImmediately() {
        assertEquals(PledgeAlertLevel.WATCH, pledge(199.0, PledgeAlertLevel.OK))
        assertEquals(PledgeAlertLevel.TOP_UP, pledge(159.0, PledgeAlertLevel.OK))
        assertEquals(PledgeAlertLevel.TOP_UP, pledge(159.0, PledgeAlertLevel.WATCH))
    }

    @Test
    fun pledgeLevel_improvesOnlyTenPointsAboveLine() {
        assertEquals(PledgeAlertLevel.TOP_UP, pledge(169.9, PledgeAlertLevel.TOP_UP))
        assertEquals(PledgeAlertLevel.WATCH, pledge(170.0, PledgeAlertLevel.TOP_UP))
        assertEquals(PledgeAlertLevel.WATCH, pledge(205.0, PledgeAlertLevel.WATCH))
        assertEquals(PledgeAlertLevel.OK, pledge(210.0, PledgeAlertLevel.WATCH))
        assertEquals(PledgeAlertLevel.OK, pledge(250.0, PledgeAlertLevel.TOP_UP))
    }

    @Test
    fun shouldNotifyPledge_onlyWhenWorse() {
        assertTrue(MaintenanceAlertRules.shouldNotifyPledge(null, PledgeAlertLevel.WATCH))
        assertTrue(MaintenanceAlertRules.shouldNotifyPledge(PledgeAlertLevel.OK, PledgeAlertLevel.WATCH))
        assertTrue(MaintenanceAlertRules.shouldNotifyPledge(PledgeAlertLevel.WATCH, PledgeAlertLevel.TOP_UP))
        assertFalse(MaintenanceAlertRules.shouldNotifyPledge(PledgeAlertLevel.TOP_UP, PledgeAlertLevel.WATCH))
        assertFalse(MaintenanceAlertRules.shouldNotifyPledge(PledgeAlertLevel.WATCH, PledgeAlertLevel.WATCH))
        assertFalse(MaintenanceAlertRules.shouldNotifyPledge(null, PledgeAlertLevel.OK))
    }

    @Test
    fun pledgeLevelCodec_roundTrip_andSkipsBrokenParts() {
        val levels = mapOf(5L to PledgeAlertLevel.OK, 3L to PledgeAlertLevel.WATCH)
        assertEquals("3:WATCH,5:OK", PledgeAlertLevelCodec.encode(levels))
        assertEquals(levels, PledgeAlertLevelCodec.decode("3:WATCH,5:OK"))
        assertEquals(mapOf(3L to PledgeAlertLevel.TOP_UP), PledgeAlertLevelCodec.decode("x:OK,3:TOP_UP,4:BAD"))
        assertEquals(emptyMap<Long, PledgeAlertLevel>(), PledgeAlertLevelCodec.decode(null))
    }
}
