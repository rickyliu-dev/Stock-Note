package com.example.stock.core.data.hedge

import com.example.stock.core.domain.hedge.repository.HedgeClock
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import javax.inject.Inject
import javax.inject.Singleton

/** 用手機的系統時間與時區 */
@Singleton
class SystemHedgeClock @Inject constructor() : HedgeClock {

    override fun today(): LocalDate = Clock.System.todayIn(TimeZone.currentSystemDefault())

    override fun now(): Instant = Clock.System.now()
}
