package com.example.stock.core.data.swing

import com.example.stock.core.domain.swing.repository.SwingClock
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.datetime.Clock
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn

/** 用手機的系統時間與時區 */
@Singleton
class SystemSwingClock @Inject constructor() : SwingClock {
    override fun today(): LocalDate = Clock.System.todayIn(TimeZone.currentSystemDefault())
}
