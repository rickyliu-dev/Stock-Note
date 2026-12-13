package com.example.stock.core.domain.hedge.calc

import kotlinx.datetime.LocalDateTime
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 雜項 24 第二段：2026-12-07 是週一 */
class FuturesTradingSessionTest {

    private fun at(day: Int, hour: Int, minute: Int) = LocalDateTime(2026, 12, day, hour, minute)

    @Test
    fun `日盤 08點45 到 13點45`() {
        assertFalse(FuturesTradingSession.isTrading(at(7, 8, 44)))
        assertTrue(FuturesTradingSession.isTrading(at(7, 8, 45)))
        assertTrue(FuturesTradingSession.isTrading(at(7, 13, 45)))
        assertFalse(FuturesTradingSession.isTrading(at(7, 14, 0)))
    }

    @Test
    fun `夜盤 15點 到隔天 05點`() {
        assertTrue(FuturesTradingSession.isTrading(at(7, 15, 0)))
        assertTrue(FuturesTradingSession.isTrading(at(7, 23, 59)))
        assertTrue(FuturesTradingSession.isTrading(at(8, 4, 59))) // 週二凌晨
        assertFalse(FuturesTradingSession.isTrading(at(8, 5, 0)))
    }

    @Test
    fun `週一凌晨沒有夜盤 週六凌晨有週五的夜盤`() {
        assertFalse(FuturesTradingSession.isTrading(at(7, 3, 0))) // 週一 03:00（週日沒有夜盤）
        assertTrue(FuturesTradingSession.isTrading(at(12, 3, 0))) // 週六 03:00
        assertFalse(FuturesTradingSession.isTrading(at(12, 9, 0))) // 週六白天
        assertFalse(FuturesTradingSession.isTrading(at(13, 16, 0))) // 週日
    }

    @Test
    fun `日盤時段 只有週一到週五 08點45 到收盤前`() {
        assertTrue(FuturesTradingSession.isDaySession(at(7, 8, 45)))
        assertTrue(FuturesTradingSession.isDaySession(at(7, 13, 44)))
        assertFalse(FuturesTradingSession.isDaySession(at(7, 13, 45))) // 收盤後改用結算價
        assertFalse(FuturesTradingSession.isDaySession(at(7, 21, 30))) // 夜盤
        assertFalse(FuturesTradingSession.isDaySession(at(8, 3, 0))) // 夜盤過午夜
        assertFalse(FuturesTradingSession.isDaySession(at(13, 10, 0))) // 週日
    }
}
