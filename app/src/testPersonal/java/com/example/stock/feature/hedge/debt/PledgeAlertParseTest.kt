package com.example.stock.feature.hedge.debt

import com.example.stock.core.domain.debt.PledgeAlertThresholds
import com.example.stock.core.domain.hedge.model.HedgeInputException
import org.junit.Assert.assertEquals
import org.junit.Test

class PledgeAlertParseTest {

    @Test
    fun parse_wholeNumbers() {
        assertEquals(PledgeAlertThresholds(210, 165), parseThresholds(" 210 ", "165"))
    }

    @Test(expected = HedgeInputException::class)
    fun parse_decimalRejected() {
        parseThresholds("200.5", "160")
    }

    @Test(expected = HedgeInputException::class)
    fun parse_emptyRejected() {
        parseThresholds("", "160")
    }
}
