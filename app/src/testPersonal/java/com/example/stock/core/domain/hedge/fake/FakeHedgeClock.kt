package com.example.stock.core.domain.hedge.fake

import com.example.stock.core.domain.hedge.repository.HedgeClock
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate

/** 測試用：可以指定「今天」 */
class FakeHedgeClock(
    var today: LocalDate = LocalDate(2026, 11, 16),
    var now: Instant = Instant.parse("2026-11-16T01:00:00Z")
) : HedgeClock {
    override fun today(): LocalDate = today
    override fun now(): Instant = now
}
