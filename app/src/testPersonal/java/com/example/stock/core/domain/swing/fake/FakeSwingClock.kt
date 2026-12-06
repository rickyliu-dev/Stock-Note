package com.example.stock.core.domain.swing.fake

import com.example.stock.core.domain.swing.repository.SwingClock
import kotlinx.datetime.LocalDate

class FakeSwingClock(var date: LocalDate) : SwingClock {
    override fun today(): LocalDate = date
}
