package com.example.stock.core.domain.debt

import com.example.stock.core.domain.hedge.model.HedgeInputException
import org.junit.Assert.assertEquals
import org.junit.Test

class PledgeAlertThresholdsTest {

    @Test
    fun defaults_watch200_topUp160() {
        val t = PledgeAlertThresholds.DEFAULT
        assertEquals(200, t.watchPercent)
        assertEquals(160, t.topUpPercent)
    }

    @Test
    fun levelOf_boundaries() {
        val t = PledgeAlertThresholds.DEFAULT
        assertEquals(PledgeAlertLevel.OK, t.levelOf(250.0))
        assertEquals(PledgeAlertLevel.OK, t.levelOf(200.0))
        assertEquals(PledgeAlertLevel.WATCH, t.levelOf(199.9))
        assertEquals(PledgeAlertLevel.WATCH, t.levelOf(160.0))
        assertEquals(PledgeAlertLevel.TOP_UP, t.levelOf(159.9))
        assertEquals(PledgeAlertLevel.TOP_UP, t.levelOf(120.0))
    }

    @Test
    fun levelOf_customLines() {
        val t = PledgeAlertThresholds.validated(watchPercent = 250, topUpPercent = 180)
        assertEquals(PledgeAlertLevel.WATCH, t.levelOf(200.0))
        assertEquals(PledgeAlertLevel.TOP_UP, t.levelOf(170.0))
    }

    @Test(expected = HedgeInputException::class)
    fun validated_topUpMustBeBelowWatch() {
        PledgeAlertThresholds.validated(watchPercent = 160, topUpPercent = 160)
    }

    @Test(expected = HedgeInputException::class)
    fun validated_below100_rejected() {
        PledgeAlertThresholds.validated(watchPercent = 150, topUpPercent = 90)
    }

    @Test(expected = HedgeInputException::class)
    fun validated_above1000_rejected() {
        PledgeAlertThresholds.validated(watchPercent = 1200, topUpPercent = 160)
    }

    @Test
    fun fromStored_missingOrBroken_fallsBackToDefault() {
        assertEquals(PledgeAlertThresholds.DEFAULT, PledgeAlertThresholds.fromStored(null, null))
        assertEquals(PledgeAlertThresholds.DEFAULT, PledgeAlertThresholds.fromStored(150, 170))
        assertEquals(PledgeAlertThresholds(220, 170), PledgeAlertThresholds.fromStored(220, 170))
    }
}
